package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.assistant.MemoryReflectionAssistant;
import codes.limingjing.aichatdemo.config.MongoChatMemoryStore;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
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

    @Value("${ai.memory.nudge-interval:5}")
    private int nudgeInterval;

    @Value("${ai.memory.reflection.enabled:true}")
    private boolean reflectionEnabled;

    @Value("${ai.memory.reflection.recent-messages-window:10}")
    private int recentMessagesWindow;

    /** 反思系统提示词(从 memory-reflection.md 加载) */
    private String reflectionPrompt;

    /** 每个 session 的轮次计数器 */
    private final ConcurrentHashMap<String, AtomicInteger> turnCounters = new ConcurrentHashMap<>();

    @PostConstruct
    public void loadPrompt() {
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
     * @param sessionId 会话 ID
     */
    public void tick(String sessionId) {
        if (!reflectionEnabled) return;
        if (sessionId == null || sessionId.isBlank()) return;

        AtomicInteger counter = turnCounters.computeIfAbsent(sessionId, k -> new AtomicInteger(0));
        int current = counter.incrementAndGet();

        if (current >= nudgeInterval) {
            counter.set(0);  // 重置计数器
            // 通过独立 Bean 触发异步,避免 @Async 自调用失效(问题 1 修复)
            reflectionExecutor.runReflection(sessionId, this::doReflection);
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
        try {
            // 读取该 session 最近的对话,作为反思的上下文
            // 反思 Agent 不绑定 chatMemoryProvider,所以必须手动传入(问题 2 修复)
            List<ChatMessage> messages = mongoChatMemoryStore.getMessages(sessionId);
            if (messages.isEmpty()) {
                log.debug("反思跳过:session {} 无历史消息", sessionId);
                return;
            }

            // 取最近 N 条消息拼成反思触发指令
            int fromIndex = Math.max(0, messages.size() - recentMessagesWindow);
            List<ChatMessage> recent = messages.subList(fromIndex, messages.size());

            StringBuilder nudge = new StringBuilder();
            nudge.append("Review the following ").append(recent.size()).append(" recent messages and ")
                 .append("decide whether any user fact (identity, personality, preferences) or agent working note (environment, tool quirks, operational rules, lessons) is worth persisting to memory.\n\n");
            nudge.append("=== Recent conversation ===\n");
            for (ChatMessage msg : recent) {
                // 问题 6 修复:按消息类型取纯文本,避免 toString() 输出类名等噪音
                String role;
                String text;
                if (msg instanceof UserMessage um) {
                    role = "User";
                    text = um.singleText();
                } else if (msg instanceof AiMessage am) {
                    role = "AI";
                    text = am.text();
                } else {
                    // 系统消息、工具消息等不纳入反思
                    continue;
                }
                nudge.append("[").append(role).append("]: ").append(text).append("\n");
            }
            nudge.append("\n=== Instructions ===\n");
            nudge.append("If saving is needed, call the memory tool (action=add, target=user or memory).\n");
            nudge.append("If nothing worth saving, reply ONLY [NO_MEMORY_UPDATE].\n");

            // 必须传入 sessionId:LangChain4j 会通过 @MemoryId 注入到 memoryTools 的 @ToolMemoryId,
            // memoryTools 才能通过 sessionResolver.resolveUserName(sessionId) 反查到用户名,
            // 否则 memory 工具会返回 "会话已失效,无法操作记忆。"(P0 bug 修复)
            String result = reflectionAssistant.reflect(sessionId, reflectionPrompt, nudge.toString());

            long elapsed = System.currentTimeMillis() - start;
            if (result != null && !result.contains("[NO_MEMORY_UPDATE]")) {
                log.info("反思完成 (session={}, 耗时={}ms): {}", sessionId, elapsed, result);
            } else {
                log.debug("反思完成 (session={}, 耗时={}ms): 无需更新", sessionId, elapsed);
            }

        } catch (Exception e) {
            // 静默失败:不影响主对话流,只打 warn 日志
            log.warn("反思失败 (session={}): {}", sessionId, e.getMessage(), e);
        }
    }

    /**
     * 清理指定 session 的计数器(会话删除时调用,避免内存泄漏)。
     */
    public void cleanup(String sessionId) {
        turnCounters.remove(sessionId);
    }
}
