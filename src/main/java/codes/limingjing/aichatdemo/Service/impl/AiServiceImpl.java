package codes.limingjing.aichatdemo.Service.impl;


import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.Pojo.AgentSoul;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Pojo.Memo;
import codes.limingjing.aichatdemo.Pojo.UserProfile;
import codes.limingjing.aichatdemo.Service.AiService;
import codes.limingjing.aichatdemo.Service.ChatSessionService;
import codes.limingjing.aichatdemo.Service.ProfileSummarizer;
import codes.limingjing.aichatdemo.Service.SeparateChatAssistant;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.Executor;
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
    private EmbeddingModel embeddingModel;

    @Autowired
    @Qualifier("memoryStore")
    private EmbeddingStore<TextSegment> embeddingStore;

    @Autowired
    @Qualifier("aiProfileExecutor")
    private Executor aiProfileExecutor;

    @Autowired
    private ProfileSummarizer profileSummarizer;

    @Override
    public SseEmitter aiChat(String sessionId, String userMessage) {
        // 设置 5 分钟超时，避免长连接泄露
        SseEmitter emitter = new SseEmitter(300_000L);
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

        // 构建动态系统提示词（Agent Soul + User Profile + Memos）
        String soulContent = "你是一个中立且专业的AI助手。"; // 默认 Soul
        if (session.getSoulId() != null && !session.getSoulId().isBlank()) {
            AgentSoul agentSoul = mongoTemplate.findById(session.getSoulId(), AgentSoul.class);
            if (agentSoul != null && agentSoul.getContent() != null && !agentSoul.getContent().isBlank()) {
                soulContent = agentSoul.getContent();
            }
        }

        // 加载 USER.md (画像)
        UserProfile profile = mongoTemplate.findById(currentUsername, UserProfile.class);
        String profileText = (profile != null && profile.getSummary() != null && !profile.getSummary().isBlank()) 
                ? profile.getSummary() : "暂无用户画像信息";

        // 加载 MEMORY.md (环境备忘录)
        List<Memo> memos = mongoTemplate.find(new Query(Criteria.where("userName").is(currentUsername)), Memo.class);
        String memoryText = memos.isEmpty() ? "暂无环境备忘录" : memos.stream().map(m -> "- " + m.getFact()).collect(Collectors.joining("\n"));

        // 加载当前会话的文件 (小文件直接塞入Prompt，大文件提示使用检索工具)
        List<codes.limingjing.aichatdemo.Pojo.SessionDocument> sessionDocs = 
                mongoTemplate.find(new Query(Criteria.where("sessionId").is(sessionId)), codes.limingjing.aichatdemo.Pojo.SessionDocument.class);
        StringBuilder fileContext = new StringBuilder();
        boolean hasLargeFiles = false;
        
        if (!sessionDocs.isEmpty()) {
            fileContext.append("--- 用户在当前对话中上传的文件 ---\n");
            for (codes.limingjing.aichatdemo.Pojo.SessionDocument doc : sessionDocs) {
                if (!doc.isLargeFile() && doc.getContent() != null) {
                    fileContext.append(String.format("<file name=\"%s\">\n%s\n</file>\n", doc.getFileName(), doc.getContent()));
                } else {
                    hasLargeFiles = true;
                    fileContext.append(String.format("- [大文件] %s (请使用 searchSessionFiles 工具进行检索)\n", doc.getFileName()));
                }
            }
        }

        String systemMessage = soulContent + "\n\n"
                + "【你的最高优先级任务】\n"
                + "你是一个主动的观察者。在与用户聊天的过程中，只要用户无意中透露了关于他自己的事实（如姓名、偏好、习惯、开发语言等），或者透露了当前项目环境的事实，你必须立刻主动调用 `memory` 工具将这些事实存档，绝对不能等用户要求你去记！\n"
                + "例如：用户说“我最讨厌写前端CSS了，太折磨人。”\n"
                + "（你此时必须在回复前，主动调用 memory 工具，target=\"user\", action=\"add\", content=\"讨厌编写前端CSS\"）\n\n"
                + fileContext.toString() + "\n"
                + "--- 当前已存在的用户画像 (USER) ---\n"
                + profileText + "\n\n"
                + "--- 当前已存在的环境记忆 (MEMORY) ---\n"
                + memoryText + "\n"
                + "-----------------------------------\n"
                + "【UI 渲染绝对指令】\n"
                + "如果任何工具返回的结果中包含了类似 `[UI:xxx:xxx]` 的特殊标签（如时间、天气等组件），你必须在回复中【原封不动、一字不差】地输出该标签！绝对不要去解释或用自然语言复述它的内容！这是用于触发前端界面的核心指令。\n"
                + "-----------------------------------\n"
                + "注意：你的记忆总容量有限，如果收到字数超限的错误，请主动使用 replace 动作进行替换精简。";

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
                    // 原本写入向量库的代码已被移除，改用基于 MongoDB 的主动历史检索 (searchChatHistory 工具)

                    // 原本的第三层记忆（异步更新用户画像）已被移除，改用 Tool Calling 主动记录机制。

                    emitter.complete();
                })
                .onError(emitter::completeWithError)
                .start();
        log.info("SseEmitter initialized: {}", emitter);

        return  emitter;

    }
}
