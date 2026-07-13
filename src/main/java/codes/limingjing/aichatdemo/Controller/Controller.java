package codes.limingjing.aichatdemo.Controller;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Pojo.Person;
import codes.limingjing.aichatdemo.Service.*;
import dev.langchain4j.service.Result;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.tool.ToolExecution;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;


@RestController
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
        System.out.println("Ai最终回复："+content);
        List<ToolExecution> toolExecutions = chat.toolExecutions();
        for (ToolExecution toolExecution : toolExecutions) {
            System.out.println("工具名称："+toolExecution.request().name());
            System.out.println("工具参数："+toolExecution.request().arguments());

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

        SseEmitter emitter = new SseEmitter(0L);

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

        TokenStream tokenStream = separateChatAssistant.chat(sessionId, userMessage);

        tokenStream.onPartialResponse(token -> {
                    fullReply.append(token);
                    try {
                        System.out.print(token);
                        emitter.send(token);
                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                })
                .beforeToolExecution(beforeToolExecution -> {
                    System.out.println();
                })
                .onToolExecuted(toolExecutionResult -> {
                    try {
                        System.out.println(toolExecutionResult.result());
                        emitter.send("【工具执行】" + toolExecutionResult.result());
                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                })
                .onCompleteResponse(response -> {
                    System.out.println();
                    // 流完成：更新会话元数据
                    chatSessionService.touch(sessionId, fullReply.toString());
                    if (isFirstMessage) {
                        chatSessionService.autoTitleFromFirstMessage(sessionId, userMessage);
                    }
                    emitter.complete();
                })
                .onError(emitter::completeWithError)
                .start();
        System.out.println(emitter);

        return emitter;
    }

    @GetMapping(value = "/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter streamChat(@RequestParam(value = "message",defaultValue = "请创作一首诗句") String message) {

        SseEmitter emitter = new SseEmitter(0L);

        TokenStream tokenStream = streamingAssistant.chat(message);

        tokenStream.onPartialResponse(token -> {
            try {
                System.out.print(token);
                emitter.send(token);
            }catch (IOException e){
                emitter.completeWithError(e);}
            })
                .onCompleteResponse(response -> {
                    System.out.println();
                    emitter.complete();
                })
                .onError(emitter::completeWithError)
                .start();
        System.out.println(emitter);

        return emitter;


    }


    @GetMapping("/extractor")
    public Person extractor(@RequestParam(value = "text",defaultValue =
            "张伟今年二十八岁，住在北京市朝阳区建国路88号的一栋老式公寓里。每个周六清晨，他都会背着那台陪了他五年的相机，先去楼下便利店买一杯热美式，然后沿着亮马河慢慢走。他喜欢摄影，尤其爱拍晨光里遛狗的老人和河面上晃动的倒影——这习惯从他大学毕业后就养成了，算起来也有好几年。上个月他刚读完一本游记，又动了去云南旅行的念头，但眼下工作忙，只能先翻翻书架上的《国家地理》过过瘾。下午他通常会窝在沙发里，泡一壶茶，翻开一本新买的小说，偶尔抬头看看窗外灰蓝色的天空。邻居常说他是个安静的人，但只有他自己知道，那些定格的画面和文字里的远方，才是他真正热闹的世界。" )
                                String text) {
        return personExtractor.extractPerson(text);
    }



}
