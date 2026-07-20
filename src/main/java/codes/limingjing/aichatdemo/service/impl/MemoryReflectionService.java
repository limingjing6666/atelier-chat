package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.assistant.MemoryReflectionAssistant;
import codes.limingjing.aichatdemo.config.MongoChatMemoryStore;
import codes.limingjing.aichatdemo.functioncall.ToolSessionResolver;
import codes.limingjing.aichatdemo.pojo.Memo;
import codes.limingjing.aichatdemo.pojo.UserProfile;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 记忆反思调度服务(方案 B + C 合并实现)。
 *
 * 设计参考:Hermes Agent 的 Periodic Nudge 机制。
 *
 * 工作流程:
 *   1. 主对话每完成一轮,AiServiceImpl.onCompleteResponse 调用 tick(sessionId)
 *   2. 本服务维护每个 session 的轮次计数器,每 N 轮触发一次异步反思
 *   3. 反思通过 MemoryReflectionAssistant 调用非流式模型
 *   4. 如果模型判断有值得记的信息,会自动调用 memoryTools 写入
 *   5. 整个过程异步执行,失败静默 + 日志,不影响主对话流
 *
 * 关键设计:
 *   - tick() 是同步入口,只做计数;真正异步反思由独立的 ReflectionExecutor执行
 *     (问题 1 修复:@Async 自调用不生效,必须拆到独立 Bean)
 *   - 反思 Agent 不绑定 chatMemoryProvider,避免污染主对话记忆
 *     (问题 2 修复:反思所需的对话由本服务手动从 MongoChatMemoryStore 读取)
 *   - 使用独立的 memoryReflectionExecutor 线程池,与文档处理隔离
 *     (问题 5 修复:避免线程池混用导致相互阻塞)
 *   - 反思 nudge 注入当前 UserProfile + Memo 快照,让反思 Agent 做增量判断
 *     (幂等性改进:参考 Hermes 的 frozen snapshot,因 LangChain4j 无 fork 机制,改为手动注入)
 *   - 根据记忆状态(空/部分/接近容量)给反思 Agent 不同的引导前缀
 *     (冷启动改进:空状态降低保存门槛,打破"空→不记→继续空"循环)
 */
@Slf4j
@Service
public class MemoryReflectionService {

    @Autowired
    private MemoryReflectionAssistant reflectionAssistant;

    @Autowired
    private MongoChatMemoryStore mongoChatMemoryStore;

    @Autowired
    private ReflectionExecutor reflectionExecutor;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private ToolSessionResolver toolSessionResolver;

    @Value("${ai.memory.nudge-interval:5}")
    private int nudgeInterval;

    @Value("${ai.memory.reflection.enabled:true}")
    private boolean reflectionEnabled;

    @Value("${ai.memory.reflection.recent-messages-window:10}")
    private int recentMessagesWindow;

    /** UserProfile.summary 的字符上限(从配置读取,与 MemoryTools 保持单一配置源) */
    @Value("${ai.memory.user-profile-limit:1375}")
    private int userProfileLimit;

    /** Memo 列表 fact 总字符上限(从配置读取,与 MemoryTools 保持单一配置源) */
    @Value("${ai.memory.memo-limit:2200}")
    private int memoLimit;

    /** 容量告警阈值(百分比) */
    private static final double CAPACITY_WARN_THRESHOLD = 0.85;

    /** 反思系统提示词(从 memory-reflection.md 加载) */
    private String reflectionPrompt;

    /** 每个 session 的轮次计数器 */
    private final ConcurrentHashMap<String, AtomicInteger> turnCounters = new ConcurrentHashMap<>();

    /**
     * 正在执行反思的 session 集合(并发保护:同一 session 的反思串行化)。
     *
     * 为什么需要它:
     *   反思是异步执行的(耗时 2-10 秒)。如果不加锁,用户在反思期间继续发消息,
     *   计数器可能再次达到阈值,触发第二次反思。两个反思任务并发跑同一 session,
     *   都看到旧 snapshot,都决定 add 同一条 → 幂等检查失效,产生重复数据。
     *
     * 设计:用 ConcurrentHashMap.newKeySet() 实现线程安全的 Set,
     *   add() 返回 false 表示已存在(即反思正在跑),跳过本次触发。
     */
    private final Set<String> inFlightReflections = ConcurrentHashMap.newKeySet();

    @PostConstruct
    public void loadPrompt() {
        // 配置校验:防止误配置为 0 导致除零异常(B1 修复)
        // 启动时 fail-fast 比运行时每次反思都抛异常好
        if (userProfileLimit <= 0 || memoLimit <= 0) {
            throw new IllegalStateException(
                    "ai.memory.user-profile-limit 和 ai.memory.memo-limit 必须大于 0,当前值: "
                            + userProfileLimit + " / " + memoLimit);
        }
        if (nudgeInterval <= 0) {
            throw new IllegalStateException("ai.memory.nudge-interval 必须大于 0,当前值: " + nudgeInterval);
        }
        if (recentMessagesWindow <= 0) {
            throw new IllegalStateException(
                    "ai.memory.reflection.recent-messages-window 必须大于 0,当前值: " + recentMessagesWindow);
        }

        try (InputStream in = new ClassPathResource("prompts/memory-reflection.md").getInputStream()) {
            reflectionPrompt = StreamUtils.copyToString(in, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("加载反思提示词文件失败: prompts/memory-reflection.md", e);
        }
    }

    /**
     * 主对话每轮完成后调用。
     * 内部维护计数器,达到 nudgeInterval 时才真正触发异步反思。
     *
     * 注意:本方法整体 try-catch,任何异常都不外泄到调用方(AiServiceImpl.onCompleteResponse),
     * 否则会影响 emitter.complete() 导致 SSE 挂起(M3 修复)。
     *
     * @param sessionId 会话 ID
     */
    public void tick(String sessionId) {
        try {
            if (!reflectionEnabled) return;
            if (sessionId == null || sessionId.isBlank()) return;

            AtomicInteger counter = turnCounters.computeIfAbsent(sessionId, k -> new AtomicInteger(0));
            int current = counter.incrementAndGet();
            log.debug("tick() 计数: sessionId={}, 当前轮次={}/{}, 是否触发={}",
                    sessionId, current, nudgeInterval, current >= nudgeInterval);

            if (current >= nudgeInterval) {
                // 并发保护:同一 session 若已有反思在跑,跳过本次触发
                // 避免两个反思任务并发看到旧 snapshot,都决定 add 同一条,导致幂等检查失效
                if (!inFlightReflections.add(sessionId)) {
                    log.info("跳过反思触发:session {} 已有反思在执行,等下一轮", sessionId);
                    // 注意:这里不重置 counter,让下一轮再来判断(M1 修复)
                    // 之前 counter.set(0) 在这里之前执行,导致这批消息被"消费"未触发反思
                    return;
                }
                // 通过独立 Bean 触发异步,避免 @Async 自调用失效(问题 1 修复)
                log.info("触发异步反思: sessionId={}, 触发轮次={}/{}", sessionId, current, nudgeInterval);
                boolean submitted = reflectionExecutor.runReflection(sessionId, this::doReflection);
                if (submitted) {
                    // 提交成功才重置计数器,失败时保留计数让下一轮继续累积(M1 修复)
                    counter.set(0);
                } else {
                    // 提交失败(队列满),必须清除 inFlightReflections 标记,否则永久阻塞(P0 修复)
                    inFlightReflections.remove(sessionId);
                    log.warn("反思提交失败,已清除 inFlight 标记: session {}", sessionId);
                }
            }
        } catch (Exception e) {
            // 兜底:tick 本身不允许抛异常,否则会阻塞 AiServiceImpl 的 emitter.complete()
            log.warn("tick 异常 (session={}): {}", sessionId, e.getMessage(), e);
        }
    }

    /**
     * 真正的反思逻辑(由 ReflectionExecutor 在独立线程池异步调用)。
     * 失败静默 + 日志,不影响主对话流。
     *
     * @param sessionId 会话 ID
     */
    private void doReflection(String sessionId) {
        long start = System.currentTimeMillis();
        log.debug("doReflection 开始: sessionId={}", sessionId);
        try {
            // 1. 通过 sessionId 反查 userName(参考 ToolSessionResolver 的做法,避免 ThreadLocal)
            String userName = toolSessionResolver.resolveUserName(sessionId);
            if (userName == null) {
                log.warn("反思跳过:session {} 无法解析 userName(会话已失效?)", sessionId);
                return;
            }

            // 2. 读取已有记忆快照(UserProfile + Memo 列表),让反思 Agent 做增量判断
            UserProfile userProfile = mongoTemplate.findOne(
                    Query.query(Criteria.where("_id").is(userName)), UserProfile.class);
            List<Memo> memos = mongoTemplate.find(
                    Query.query(Criteria.where("userName").is(userName)), Memo.class);

            String profileSummary = (userProfile != null && userProfile.getSummary() != null)
                    ? userProfile.getSummary() : "";
            int profileLen = profileSummary.length();
            int memoLen = memos.stream().mapToInt(m -> m.getFact() != null ? m.getFact().length() : 0).sum();

            log.debug("doReflection 记忆快照: sessionId={}, userName={}, profileLen={}/{}, memoCount={}, memoLen={}/{}",
                    sessionId, userName, profileLen, userProfileLimit, memos.size(), memoLen, memoLimit);

            // 3. 读取该 session 最近的对话,作为反思的上下文
            // 反思 Agent 不绑定 chatMemoryProvider,所以必须手动传入(问题 2 修复)
            List<ChatMessage> messages = mongoChatMemoryStore.getMessages(sessionId);
            // 防御:虽然 MongoChatMemoryStore 实现上不返回 null,但保险起见
            if (messages == null || messages.isEmpty()) {
                log.info("反思跳过:session {} 无历史消息", sessionId);
                return;
            }

            // 取最近 N 条消息拼成反思触发指令
            int fromIndex = Math.max(0, messages.size() - recentMessagesWindow);
            List<ChatMessage> recent = messages.subList(fromIndex, messages.size());

            // 4. 拼 nudge:已有记忆快照 + 状态引导 + 最近对话 + 指令
            StringBuilder nudge = new StringBuilder();

            // 4.1 已有记忆快照段(让反思 Agent 能看到当前已存了什么)
            appendMemorySnapshot(nudge, profileSummary, profileLen, memos, memoLen);

            // 4.2 状态感知引导(空/部分/接近容量三档)
            appendStateAwareGuidance(nudge, profileLen, memoLen, memos.size());

            // 4.3 最近对话段
            nudge.append("\n=== Recent conversation (last ").append(recent.size()).append(" messages) ===\n");
            int appendedMsgCount = 0;
            for (ChatMessage msg : recent) {
                // 按消息类型取纯文本,避免 toString() 输出类名等噪音
                // 跳过 ToolExecutionResultMessage、SystemMessage、纯工具调用的 AiMessage
                String role;
                String text;
                if (msg instanceof UserMessage um) {
                    role = "User";
                    text = um.singleText();
                } else if (msg instanceof AiMessage am) {
                    role = "AI";
                    text = am.text();
                    if (text == null || text.isBlank()) {
                        // 跳过纯工具调用(无文本内容)的 AiMessage,避免拼出 [AI]: null 噪音
                        continue;
                    }
                } else {
                    // 系统消息、工具消息等不纳入反思
                    continue;
                }
                nudge.append("[").append(role).append("]: ").append(text).append("\n");
                appendedMsgCount++;
            }
            nudge.append("(实际纳入反思的消息数: ").append(appendedMsgCount).append(")\n");

            // 4.4 指令段(精简,具体规则在 reflectionPrompt 里,nudge 只做状态指引避免双重指令冲突)
            nudge.append("\n=== Instructions ===\n");
            nudge.append("Follow the rules in your system prompt to decide whether to save.\n");
            nudge.append("- If saving: call the memory tool with appropriate action/target/content.\n");
            nudge.append("- If nothing worth saving: reply ONLY [NO_MEMORY_UPDATE].\n");

            // 4.5 长度上限保护(防御性截断)
            // 场景:用户粘贴大段代码或工具返回长结果,nudge 可能堆到 50K+ 字符,无硬上限会超 token
            // 策略:超过 30000 字符时,保留头部(snapshot + guidance + 指令,约 2K)和尾部(最近对话),
            //       截断中间较早的对话,并明确告知模型有省略
            final int NUDGE_LIMIT = 30000;
            if (nudge.length() > NUDGE_LIMIT) {
                int originalLen = nudge.length();
                int headLen = 2000;
                int tailLen = Math.min(8000, originalLen - headLen);
                String head = nudge.substring(0, headLen);
                String tail = nudge.substring(originalLen - tailLen);
                // 实际省略的字符数 = 原始长度 - 头部长度 - 尾部长度
                int omittedLen = originalLen - headLen - tailLen;
                nudge = new StringBuilder(head)
                        .append("\n...(早中期对话已省略以控制长度,共省略 ")
                        .append(omittedLen)
                        .append(" 字符)...\n\n")
                        .append(tail);
                log.warn("nudge 超长截断: sessionId={}, 原长度={}, 省略={}, 截断后={}",
                        sessionId, originalLen, omittedLen, nudge.length());
            }

            // 5. 必须传入 sessionId:LangChain4j 会通过 @MemoryId 注入到 memoryTools 的 @ToolMemoryId,
            // memoryTools 才能通过 sessionResolver.resolveUserName(sessionId) 反查到用户名,
            // 否则 memory 工具会返回 "会话已失效,无法操作记忆。"(P0 bug 修复)
            log.debug("doReflection 调用 reflectionAssistant.reflect: sessionId={}, nudge长度={}",
                    sessionId, nudge.length());
            String result = reflectionAssistant.reflect(sessionId, reflectionPrompt, nudge.toString());
            log.debug("doReflection reflect 完成: sessionId={}, result长度={}",
                    sessionId, result == null ? 0 : result.length());

            long elapsed = System.currentTimeMillis() - start;
            if (result != null && !result.contains("[NO_MEMORY_UPDATE]")) {
                log.info("反思完成 (session={}, userName={}, 耗时={}ms): {}",
                        sessionId, userName, elapsed,
                        result.length() > 300 ? result.substring(0, 300) + "..." : result);
            } else {
                // 关键修复:之前 debug 级别导致"无需更新"日志被过滤,造成反思"看似没跑"的错觉
                log.info("反思完成 (session={}, userName={}, 耗时={}ms): 无需更新",
                        sessionId, userName, elapsed);
            }

        } catch (Exception e) {
            // 静默失败:不影响主对话流,只打 warn 日志
            log.warn("反思失败 (session={}): {}", sessionId, e.getMessage(), e);
        } finally {
            // 无论成功/失败,都清除 in-flight 标记,允许下次反思触发
            // 关键:必须在 finally 块里清除,否则一次失败会永久阻塞该 session 的反思
            inFlightReflections.remove(sessionId);
        }
    }

    /**
     * 拼接已有记忆快照段(让反思 Agent 能看到当前已存了什么)。
     * 参考 Hermes 的 MEMORY.md / USER.md 注入到 system prompt 的做法,
     * 因 LangChain4j 无 fork 机制,改为手动注入到 nudge。
     */
    private void appendMemorySnapshot(StringBuilder nudge, String profileSummary, int profileLen,
                                       List<Memo> memos, int memoLen) {
        nudge.append("=== Current memory snapshot ===\n");

        // UserProfile 段
        nudge.append("User Profile (").append(profileLen).append("/").append(userProfileLimit)
             .append(" chars, ").append(profileLen * 100 / userProfileLimit).append("% full): ");
        if (profileSummary.isEmpty()) {
            nudge.append("(empty - NEW USER)\n");
        } else {
            nudge.append("\n").append(profileSummary.replace("§", "\n  - ")).append("\n");
        }

        // Memo 段
        nudge.append("Memos (").append(memoLen).append("/").append(memoLimit)
             .append(" chars, ").append(memoLen * 100 / memoLimit).append("% full, ")
             .append(memos.size()).append(" entries): ");
        if (memos.isEmpty()) {
            nudge.append("(empty - no working notes)\n");
        } else {
            nudge.append("\n");
            for (int i = 0; i < memos.size(); i++) {
                Memo m = memos.get(i);
                // 防御:fact 理论上不会 null(写入时校验过),但脏数据可能存在
                String fact = m.getFact() != null ? m.getFact() : "(null)";
                nudge.append("  ").append(i + 1).append(". ").append(fact).append("\n");
            }
        }
    }

    /**
     * 根据当前记忆状态(空/部分填充/接近容量)给反思 Agent 不同的引导前缀。
     *
     * - 空状态:降低保存门槛,打破冷启动死循环
     * - 部分填充:只保存 genuinely NEW info,用 replace 修正已有条目
     * - 接近容量:强制用 replace 合并,不要 add
     */
    private void appendStateAwareGuidance(StringBuilder nudge, int profileLen, int memoLen, int memoCount) {
        nudge.append("\n=== State-aware guidance ===\n");
        boolean profileEmpty = profileLen == 0;
        boolean memoEmpty = memoCount == 0;
        boolean profileNearCap = profileLen >= userProfileLimit * CAPACITY_WARN_THRESHOLD;
        boolean memoNearCap = memoLen >= memoLimit * CAPACITY_WARN_THRESHOLD;

        if (profileEmpty && memoEmpty) {
            // 冷启动状态:降低保存门槛
            nudge.append("⚠️ Cold start: This is a NEW USER with no stored memory.\n");
            nudge.append("Pay EXTRA attention to any self-introduction, identity, role, tech stack, or preference signals.\n");
            nudge.append("It's better to save a basic fact now than leave the profile empty.\n");
            nudge.append("Even seemingly obvious facts (e.g., 'User is a Java developer') should be saved — they're not obvious to a fresh AI assistant.\n");
            nudge.append("Don't wait for 'explicit' signals — infer from context. If the user asks about Spring Boot, save 'User works with Spring Boot'.\n");
        } else if (profileNearCap || memoNearCap) {
            // 接近容量:强制用 replace 合并
            nudge.append("⚠️ Near capacity: At least one memory target is near its limit.\n");
            nudge.append("Only save truly significant new facts.\n");
            nudge.append("If new info overlaps with existing entries, MUST use action=replace to merge instead of action=add.\n");
            nudge.append("If unsure whether to save, prefer [NO_MEMORY_UPDATE] over adding low-value entries.\n");
        } else {
            // 部分填充:增量判断
            nudge.append("↑ You can see what's already saved above. Only save NEW information that's NOT already covered.\n");
            nudge.append("If a fact CORRECTS or REFINES an existing entry, use action=replace with oldText (a unique substring of the existing entry).\n");
            nudge.append("If the recent conversation is already well-represented in the snapshot, reply [NO_MEMORY_UPDATE].\n");
        }
    }

    /**
     * 清理指定 session 的计数器和 in-flight 标记(会话删除时调用,避免内存泄漏)。
     *
     * 注意:本方法当前无调用方(会话删除事件未接入),属于预防性 API。
     * 若未来观察到 turnCounters 内存增长,需在 ChatSessionService.deleteSession 里调用本方法。
     */
    public void cleanup(String sessionId) {
        turnCounters.remove(sessionId);
        inFlightReflections.remove(sessionId);
    }
}
