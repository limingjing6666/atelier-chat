package codes.limingjing.aichatdemo.service.impl;


import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.Common.DefaultAgentSoul;
import codes.limingjing.aichatdemo.pojo.AgentSoul;
import codes.limingjing.aichatdemo.pojo.ChatSession;
import codes.limingjing.aichatdemo.pojo.Memo;
import codes.limingjing.aichatdemo.pojo.SessionDocument;
import codes.limingjing.aichatdemo.pojo.UserProfile;
import codes.limingjing.aichatdemo.service.AiService;
import codes.limingjing.aichatdemo.service.ChatSessionService;
import codes.limingjing.aichatdemo.assistant.SeparateChatAssistant;
import codes.limingjing.aichatdemo.service.SystemPromptBuilder;
import dev.langchain4j.service.TokenStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static java.util.Collections.singletonMap;

@Service
@Slf4j
public class AiServiceImpl implements AiService {

    @Autowired
    ChatSessionService chatSessionService;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private SeparateChatAssistant separateChatAssistant;

    @Autowired
    private SystemPromptBuilder systemPromptBuilder;

    @Autowired
    private MemoryReflectionService memoryReflectionService;

    @Value("${ai.sse-timeout-ms}")
    private long sseTimeoutMs;

    /** 会话级系统提示词快照缓存：sessionId → 冻结的 systemMessage */
    private final ConcurrentHashMap<String, String> promptSnapshotCache = new ConcurrentHashMap<>();

    @Override
    public SseEmitter aiChat(String sessionId, String userMessage) {
        // SSE 超时(默认 5 分钟,可通过 yml 配置),避免长连接泄露
        SseEmitter emitter = new SseEmitter(sseTimeoutMs);
        emitter.onTimeout(emitter::complete);

        // 防御：sessionId 不存在直接报错，避免静默失败
        ChatSession session = chatSessionService.getById(sessionId);
        if (session == null) {
            emitter.completeWithError(new IllegalArgumentException(
                    "sessionId 不存在: " + sessionId + "，请先调用 POST /v1/api/sessions 创建"));
            return emitter;
        }

        // 归属校验：这个会话是不是当前登录用户的？
        // 防止 userA 拿到 userB 的 sessionId 后调 /seq 偷看 / 注入 userB 的记忆。
        String currentUsername = BaseContext.getCurrentUserName();
        if (currentUsername == null) {
            emitter.completeWithError(new IllegalStateException("未登录"));
            return emitter;
        }
        if (!currentUsername.equals(session.getUserName())) {
            emitter.completeWithError(new IllegalAccessException(
                    "无权访问此 session（归属不匹配）"));
            return emitter;
        }

        boolean isFirstMessage = (session.getMessageCount() == 0);

        // 累积 token，用于流结束后写 preview 字段
        StringBuilder fullReply = new StringBuilder();

        // 获取或构建会话级系统提示词快照
        // 同一 session 内复用快照，保证 System Prompt 不变，命中前缀缓存
        String systemMessage = promptSnapshotCache.get(sessionId);
        if (systemMessage == null) {
            systemMessage = buildSystemPrompt(session, currentUsername);
            promptSnapshotCache.put(sessionId, systemMessage);
        }
//        log.info("systemPrompt:\n{}", systemMessage);

        TokenStream tokenStream = separateChatAssistant.chat(sessionId, systemMessage, userMessage);

        // 新增：标记客户端是否保持连接
        java.util.concurrent.atomic.AtomicBoolean clientConnected = new java.util.concurrent.atomic.AtomicBoolean(true);

        tokenStream.onPartialResponse(token -> {
                    fullReply.append(token);
                    if (clientConnected.get()) {
                        try {
                            // 用 JSON 对象包装 token，避免直接发 String 时 \n 破坏 SSE 结构
                            // 且自动使用 UTF-8 编码，防止中文乱码。
                            emitter.send(singletonMap("text", token), MediaType.APPLICATION_JSON);
                        } catch (Exception e) {
                            // 核心修复：如果客户端断开连接（如刷新网页），不要抛出异常中断流！
                            // 只需标记断开，停止发送，但让大模型继续把话在后台说完，确保记忆完整落库。
                            clientConnected.set(false);
                            log.warn("客户端已断开 SSE 连接 (如刷新网页)，转为后台静默生成，以保证记忆完整性。");
                            // 移除 emitter.completeWithError(e);
                        }
                    }
                })
                .beforeToolExecution(beforeToolExecution -> {
                    log.info("准备执行工具...");
                })
                .onToolExecuted(toolExecutionResult -> {
                    log.info("工具执行完毕，正在生成回复...");
                    // 注意：不要把 toolExecutionResult.result() 发给前端！
                    // 这会让用户的聊天界面充满恶心的 JSON 源码。大模型自己会根据这个结果生成自然语言。
                })
                .onCompleteResponse(response -> {
                    log.info("对话流处理完成，sessionId={}", sessionId);
                    // 流完成：更新会话元数据
                    chatSessionService.touch(sessionId, fullReply.toString());
                    if (isFirstMessage) {
                        chatSessionService.autoTitleFromFirstMessage(sessionId, userMessage);
                    }

                    // 先关闭 SSE,再触发反思(问题 5 修复)
                    // 原顺序 tick → complete 语义倒置:tick 是"对话后反思",应在用户收到结束信号之后触发
                    // 虽然 tick 内部有 try-catch 不阻塞,但交换顺序能确保即使未来有人在 tick 加同步逻辑,
                    // 也不影响 SSE 正常关闭,也不让用户多等
                    emitter.complete();

                    // 触发记忆反思:每 N 轮异步检查是否有值得保存到 memory 的信息
                    // 参考 Hermes Agent 的 Periodic Nudge 机制,不依赖模型自觉
                    memoryReflectionService.tick(sessionId);
                })
                .onError(emitter::completeWithError)
                .start();
        log.info("SseEmitter initialized: {}", emitter);

        return  emitter;

    }

    /**
     * 从数据库加载数据并构建系统提示词。
     * 仅在快照缺失时调用（首条消息或服务重启后）。
     */
    private String buildSystemPrompt(ChatSession session, String currentUsername) {
        // 加载 Agent Soul
        String soulContent = DefaultAgentSoul.soulContent;

        if (session.getSoulId() != null && !session.getSoulId().isBlank()) {
            AgentSoul agentSoul = mongoTemplate.findById(session.getSoulId(), AgentSoul.class);
            if (agentSoul != null && agentSoul.getContent() != null && !agentSoul.getContent().isBlank()) {
                soulContent = agentSoul.getContent();
            }
        }
//        log.info("soulContent:\n{}", soulContent);

        // 加载 USER.md (画像)
        UserProfile profile = mongoTemplate.findById(currentUsername, UserProfile.class);
        String profileText = (profile != null && profile.getSummary() != null && !profile.getSummary().isBlank())
                ? profile.getSummary() : "暂无用户画像信息";
//        log.info("profileText:{}", profileText);

        // 加载 MEMORY.md (工作笔记)
        List<Memo> memos = mongoTemplate.find(new Query(Criteria.where("userName").is(currentUsername)), Memo.class);
        String memoryText = memos.isEmpty() ? "暂无相关记忆" : memos.stream().map(m -> "- " + m.getFact()).collect(Collectors.joining("\n"));
//        log.info("memoryText:{}", memoryText);
        // 加载当前会话的文件 (小文件直接塞入Prompt，大文件提示使用检索工具)
        List<SessionDocument> sessionDocs = mongoTemplate.find(new Query(Criteria.where("sessionId").is(session.getId())), SessionDocument.class);
        StringBuilder fileContext = new StringBuilder();
        if (!sessionDocs.isEmpty()) {
            fileContext.append("--- 用户在当前对话中上传的文件 ---\n");
            for (SessionDocument doc : sessionDocs) {
                if (!doc.isLargeFile() && doc.getContent() != null) {
                    fileContext.append(String.format("<file name=\"%s\">\n%s\n</file>\n", doc.getFileName(), doc.getContent()));
                } else {
                    fileContext.append(String.format("- [大文件] %s (请使用 searchSessionFiles 工具进行检索)\n", doc.getFileName()));
                }
            }
        }

        return systemPromptBuilder.build(soulContent, profileText, memoryText, fileContext.toString());
    }

    /**
     * 使指定会话的系统提示词快照失效。
     * 当用户在会话中上传新文件等需要刷新上下文时调用。
     */
    public void invalidateSnapshot(String sessionId) {
        promptSnapshotCache.remove(sessionId);
    }
}
