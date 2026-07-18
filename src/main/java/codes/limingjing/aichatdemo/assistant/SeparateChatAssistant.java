package codes.limingjing.aichatdemo.assistant;

import dev.langchain4j.service.*;
import dev.langchain4j.service.spring.AiService;

import static dev.langchain4j.service.spring.AiServiceWiringMode.EXPLICIT;

@AiService(
        wiringMode = EXPLICIT,
        streamingChatModel = "openAiStreamingChatModel",
        chatMemoryProvider = "chatMemoryProvider",
        tools = {"internetTools", "emailTools", "memoryTools",
                 "knowledgeTools", "documentTools", "githubTools"},
        contentRetriever = "userAwareContentRetriever"
)
public interface SeparateChatAssistant {

    @SystemMessage("{{sys}}")
    TokenStream chat(@MemoryId String sessionId, @V("sys") String sys, @UserMessage String userMessage);
}
