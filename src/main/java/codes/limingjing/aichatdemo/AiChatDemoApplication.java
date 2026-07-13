package codes.limingjing.aichatdemo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class AiChatDemoApplication {

    public static void main(String[] args) {

        // 显式指定 LangChain4j 使用 JDK 的 HTTP Client (推荐，兼容性最好)
        System.setProperty(
                "langchain4j.http.clientBuilderFactory",
                "dev.langchain4j.http.client.jdk.JdkHttpClientBuilderFactory"
        );

        SpringApplication.run(AiChatDemoApplication.class, args);
    }

}
