package codes.limingjing.aichatdemo.Service;


import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;

import static dev.langchain4j.service.spring.AiServiceWiringMode.EXPLICIT;

@AiService(
        wiringMode = EXPLICIT,
        streamingChatModel = "openAiStreamingChatModel"
)
public interface StreamingAssistant {
    @SystemMessage("你是一位比肩李白的现代的仿古代诗诗人")
    TokenStream chat(@UserMessage String userMessage);
}
