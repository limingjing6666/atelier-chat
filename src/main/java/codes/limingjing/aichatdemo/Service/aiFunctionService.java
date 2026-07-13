package codes.limingjing.aichatdemo.Service;


import dev.langchain4j.service.Result;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.spring.AiService;


import static dev.langchain4j.service.spring.AiServiceWiringMode.EXPLICIT;

@AiService(
        wiringMode = EXPLICIT,
        chatModel = "openAiChatModel",
        tools = "tools",
        contentRetriever = "contentRetriever"
)
public interface aiFunctionService {
    @SystemMessage("You are a polite assistant")
    Result<String> chat(String userMessage);

}
