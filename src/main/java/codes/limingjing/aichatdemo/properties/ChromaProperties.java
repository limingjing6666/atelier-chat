package codes.limingjing.aichatdemo.properties;


import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@ConfigurationProperties(prefix = "chroma")
@Component
@Data
public class ChromaProperties {

    private String baseUrl;
    private String apiVersion;
    private boolean logRequests;
    private boolean logResponses;
    private Collections collections;

    @Data
    public static class Collections {
        private String knowledge;
        private String memory;
    }

}
