package codes.limingjing.aichatdemo.Service;


import codes.limingjing.aichatdemo.Pojo.Person;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.spring.AiService;

@AiService(
        chatModel = "openAiChatModel"
)
public interface personExtractor {
    @SystemMessage("你是一个个人信息提取器")
    @UserMessage("提取{{it}}里面的个人信息")
    Person extractPerson(String text);
}
