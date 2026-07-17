package codes.limingjing.aichatdemo.Controller;

import codes.limingjing.aichatdemo.Service.AiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;


@RestController
@Slf4j
public class AiController {


//    private ChatLanguageModel chatLanguageModel;
//
//    public Controller(ChatLanguageModel chatLanguageModel) {
//        this.chatLanguageModel = chatLanguageModel;
//    }


    @Autowired
    private AiService aiService;

    /**
     * 会话元数据服务。
     * 流式对话完成时调用 touch() 更新 updateTime/messageCount/preview，
     * 首条消息时调用 autoTitleFromFirstMessage() 自动起标题。
     */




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
        return aiService.aiChat(sessionId, userMessage);

    }

}
