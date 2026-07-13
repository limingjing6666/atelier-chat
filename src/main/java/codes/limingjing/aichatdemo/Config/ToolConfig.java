package codes.limingjing.aichatdemo.Config;


import codes.limingjing.aichatdemo.FunctionCall.Tools;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ToolConfig {
    @Bean
    public Tools tools() {
        return new Tools();
    }
}
