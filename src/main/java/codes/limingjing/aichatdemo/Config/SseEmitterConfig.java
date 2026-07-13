package codes.limingjing.aichatdemo.Config;


import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

//@Configuration
public class SseEmitterConfig {
//    @Bean
    public SseEmitter sseEmitter() {
        SseEmitter emitter = new SseEmitter();
        return emitter;
    }

}
