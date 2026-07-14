package codes.limingjing.aichatdemo.Service;


import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public interface AiService {
     SseEmitter aiChat(String sessionId, String userMessage);
}
