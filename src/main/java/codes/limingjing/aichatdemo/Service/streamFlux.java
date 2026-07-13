package codes.limingjing.aichatdemo.Service;


import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;
import reactor.core.publisher.Flux;

import static dev.langchain4j.service.spring.AiServiceWiringMode.EXPLICIT;

@AiService(
        wiringMode =EXPLICIT,
        streamingChatModel = "openAiStreamingChatModel"
)
public interface streamFlux {
    @SystemMessage("你是一位小助手")
    Flux<String> chat(@UserMessage String userMessage);
}
