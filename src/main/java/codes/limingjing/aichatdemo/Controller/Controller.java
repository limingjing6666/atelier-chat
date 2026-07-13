package codes.limingjing.aichatdemo.Controller;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Pojo.Person;
import codes.limingjing.aichatdemo.Pojo.UserProfile;
import codes.limingjing.aichatdemo.Service.*;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.service.Result;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.tool.ToolExecution;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;


@RestController
@Slf4j
public class Controller {


//    private ChatLanguageModel chatLanguageModel;
//
//    public Controller(ChatLanguageModel chatLanguageModel) {
//        this.chatLanguageModel = chatLanguageModel;
//    }
    @Autowired
    private aiFunctionService aiFunctionService;

    @Autowired
    private MemoryChatAssistant memoryChatAssistant;

    @Autowired
    private SeparateChatAssistant separateChatAssistant;

    @Autowired
    private StreamingAssistant streamingAssistant;

    @Autowired
   private personExtractor personExtractor;

    @Autowired
    private ProfileSummarizer profileSummarizer;

    @Autowired
    private org.springframework.data.mongodb.core.MongoTemplate mongoTemplate;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    @Qualifier("memoryStore")
    private EmbeddingStore<TextSegment> embeddingStore;

    /**
     * 会话元数据服务。
     * 流式对话完成时调用 touch() 更新 updateTime/messageCount/preview，
     * 首条消息时调用 autoTitleFromFirstMessage() 自动起标题。
     */
    @Autowired
    private ChatSessionService chatSessionService;


    /**
     * 简单单次调用LLM api
     * @param message
     * @return
     */
    @RequestMapping("/sendMessage")
    public String sendMessage(@RequestParam(value = "message",defaultValue = "hello") String message){
        Result<String> chat = aiFunctionService.chat(message);
        String content = chat.content();
        log.info("Ai最终回复：{}", content);
        List<ToolExecution> toolExecutions = chat.toolExecutions();
        for (ToolExecution toolExecution : toolExecutions) {
            log.info("工具名称：{}", toolExecution.request().name());
            log.info("工具参数：{}", toolExecution.request().arguments());

        }
        return content;
    }

    /**
     * 连续对话（有记忆）
     * @param message
     * @return
     */
    @RequestMapping("/conversion")
    public String conversion(@RequestParam(value = "message",defaultValue = "hello") String message){
        return memoryChatAssistant.chat(message);
    }

    /**
     * 流式对话端点（多会话版本）。
     *
     * 改动：
     *   1. @PostMapping + produces=text/event-stream;charset=UTF-8
     *      之前是 @RequestMapping（默认 GET），现在改 POST。
     *      charset=UTF-8 显式声明，中文 token 不会乱码。
     *   2. sessionId 来源：前端从 SessionController 拿到稳定的 sessionId，
     *      后端不再生成。记忆才能跨请求保留。
     *   3. 流完成时调用 chatSessionService.touch() 更新 updateTime/messageCount/preview。
     *   4. 首条消息（messageCount==0）调用 autoTitleFromFirstMessage() 自动起标题。
     *
     * sessionId === memoryId：底层 MongoChatMemoryStore 用 _id 当主键，
     * 所以 sessionId 同时就是 LangChain4j 的 @MemoryId，三者完全等价。
     */
    @PostMapping(value = "/seq", produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
    public SseEmitter chat(@RequestParam("sessionId") String sessionId,
                           @RequestParam("userMessage") String userMessage){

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

        // 查用户画像，构建动态系统提示词（第三层记忆注入）
        UserProfile profile = mongoTemplate.findById(currentUsername, UserProfile.class);
        String profileText = (profile != null && profile.getSummary() != null) ? profile.getSummary() : "暂无用户画像信息";
        String systemMessage = "你是一个友好的AI助手。以下是关于当前用户的画像信息，请在回答时参考：\n" + profileText;

        TokenStream tokenStream = separateChatAssistant.chat(sessionId, systemMessage, userMessage);

        tokenStream.onPartialResponse(token -> {
                    fullReply.append(token);
                    try {
                        // 用 JSON 对象包装 token，避免直接发 String 时 \n 破坏 SSE 结构
                        // 且自动使用 UTF-8 编码，防止中文乱码。
                        emitter.send(java.util.Collections.singletonMap("text", token), org.springframework.http.MediaType.APPLICATION_JSON);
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
                    java.util.concurrent.CompletableFuture.runAsync(() -> {
                        try {
                            String username = currentUsername;
                            // 1. 从数据库取当前用户的旧画像
                            codes.limingjing.aichatdemo.Pojo.UserProfile userProfile = mongoTemplate.findById(username, codes.limingjing.aichatdemo.Pojo.UserProfile.class);
                            String oldProfile = (userProfile != null && userProfile.getSummary() != null) ? userProfile.getSummary() : "暂无";
                            
                            // 2. 调用大模型总结新画像
                            String newSummary = profileSummarizer.summarize(oldProfile, conversationSnippet);
                            
                            // 3. 写回数据库（upsert）
                            codes.limingjing.aichatdemo.Pojo.UserProfile updated = new codes.limingjing.aichatdemo.Pojo.UserProfile(username, newSummary, new java.util.Date());
                            mongoTemplate.save(updated);
                            
                            log.info("用户画像已异步更新：{}", username);
                        } catch (Exception e) {
                            log.warn("画像更新失败（不影响主流程）", e);
                        }
                    });

                    emitter.complete();
                })
                .onError(emitter::completeWithError)
                .start();
        log.info("SseEmitter initialized: {}", emitter);

        return emitter;
    }

    @GetMapping(value = "/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter streamChat(@RequestParam(value = "message",defaultValue = "请创作一首诗句") String message) {

        SseEmitter emitter = new SseEmitter(300_000L);
        emitter.onTimeout(emitter::complete);

        TokenStream tokenStream = streamingAssistant.chat(message);

        tokenStream.onPartialResponse(token -> {
            try {
                emitter.send(java.util.Collections.singletonMap("text", token), org.springframework.http.MediaType.APPLICATION_JSON);
            }catch (Exception e){
                emitter.completeWithError(e);}
            })
                .onCompleteResponse(response -> {
                    log.info("/stream 流处理完成");
                    emitter.complete();
                })
                .onError(emitter::completeWithError)
                .start();
        log.info("SseEmitter initialized for /stream: {}", emitter);

        return emitter;

    }


    @GetMapping("/extractor")
    public Person extractor(@RequestParam(value = "text",defaultValue =
            "张伟今年二十八岁，住在北京市朝阳区建国路88号的一栋老式公寓里。每个周六清晨，他都会背着那台陪了他五年的相机，先去楼下便利店买一杯热美式，然后沿着亮马河慢慢走。他喜欢摄影，尤其爱拍晨光里遛狗的老人和河面上晃动的倒影——这习惯从他大学毕业后就养成了，算起来也有好几年。上个月他刚读完一本游记，又动了去云南旅行的念头，但眼下工作忙，只能先翻翻书架上的《国家地理》过过瘾。下午他通常会窝在沙发里，泡一壶茶，翻开一本新买的小说，偶尔抬头看看窗外灰蓝色的天空。邻居常说他是个安静的人，但只有他自己知道，那些定格的画面和文字里的远方，才是他真正热闹的世界。" )
                                String text) {
        return personExtractor.extractPerson(text);
    }



}
