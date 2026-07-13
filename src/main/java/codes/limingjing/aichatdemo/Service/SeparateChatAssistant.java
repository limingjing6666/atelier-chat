package codes.limingjing.aichatdemo.Service;


import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;

import static dev.langchain4j.service.spring.AiServiceWiringMode.EXPLICIT;

@AiService(
        wiringMode = EXPLICIT,
        streamingChatModel = "openAiStreamingChatModel",
        chatMemoryProvider = "chatMemoryProvider",
        tools = "tools",
        contentRetriever = "contentRetriever"
)
public interface SeparateChatAssistant {

    TokenStream chat(@MemoryId String sessionId, @UserMessage String userMessage);
}
