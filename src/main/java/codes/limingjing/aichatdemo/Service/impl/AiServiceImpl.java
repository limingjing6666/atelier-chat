package codes.limingjing.aichatdemo.Service.impl;


import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.Pojo.AgentSoul;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Pojo.UserProfile;
import codes.limingjing.aichatdemo.Service.AiService;
import codes.limingjing.aichatdemo.Service.ChatSessionService;
import codes.limingjing.aichatdemo.Service.ProfileSummarizer;
import codes.limingjing.aichatdemo.Service.SeparateChatAssistant;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.service.TokenStream;

import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.concurrent.Executor;

import static java.util.Collections.singletonMap;
import static java.util.concurrent.CompletableFuture.runAsync;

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

        // 构建动态系统提示词（Agent Soul + User Profile）
        String soulContent = "你是一个中立且专业的AI助手。"; // 默认 Soul
        if (session.getSoulId() != null && !session.getSoulId().isBlank()) {
            AgentSoul agentSoul = mongoTemplate.findById(session.getSoulId(), AgentSoul.class);
            if (agentSoul != null && agentSoul.getContent() != null && !agentSoul.getContent().isBlank()) {
                soulContent = agentSoul.getContent();
            }
        }

        UserProfile profile = mongoTemplate.findById(currentUsername, UserProfile.class);
        String profileText = (profile != null && profile.getSummary() != null) ? profile.getSummary() : "暂无用户画像信息";
        String systemMessage = soulContent + "\n\n# 以下是当前用户的档案（作为背景参考）：\n" + profileText;

        TokenStream tokenStream = separateChatAssistant.chat(sessionId, systemMessage, userMessage);

        tokenStream.onPartialResponse(token -> {
                    fullReply.append(token);
                    try {
                        // 用 JSON 对象包装 token，避免直接发 String 时 \n 破坏 SSE 结构
                        // 且自动使用 UTF-8 编码，防止中文乱码。
                        emitter.send(singletonMap("text", token), MediaType.APPLICATION_JSON);
                    } catch (Exception e) {
                        emitter.completeWithError(e);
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
                    //新增：把这轮对话存入向量库，实现长期语义记忆
                    //格式：把用户问题和ai回复拼在一起，形成一段完整的对话摘要
                    String conversationSnippet = "用户问："+ userMessage +"\nAI回答："+fullReply.toString();
                    TextSegment segment = TextSegment.from(conversationSnippet);
                    Embedding embedding = embeddingModel.embed(segment).content();
                    embeddingStore.add(embedding,segment);

                    // 【新增第三层记忆】异步更新用户画像（不阻塞 SSE 响应）
                    runAsync(() -> {
                        try {
                            String username = currentUsername;
                            // 1. 从数据库取当前用户的旧画像
                            codes.limingjing.aichatdemo.Pojo.UserProfile userProfile = mongoTemplate.findById(username, codes.limingjing.aichatdemo.Pojo.UserProfile.class);
                            String oldProfile = (userProfile != null && userProfile.getSummary() != null) ? userProfile.getSummary() : "暂无";

                            // 2. 调用大模型总结新画像
                            String newSummary = profileSummarizer.summarize(oldProfile, conversationSnippet);

                            log.info("新画像:{}", newSummary);

                            // 3. 写回数据库（upsert）
                            codes.limingjing.aichatdemo.Pojo.UserProfile updated = new codes.limingjing.aichatdemo.Pojo.UserProfile(username, newSummary, new java.util.Date());
                            mongoTemplate.save(updated);

                            log.info("用户画像已异步更新：{}", username);
                        } catch (Exception e) {
                            log.warn("画像更新失败（不影响主流程）", e);
                        }
                    },aiProfileExecutor);

                    emitter.complete();
                })
                .onError(emitter::completeWithError)
                .start();
        log.info("SseEmitter initialized: {}", emitter);

        return  emitter;

    }
}
