package codes.limingjing.aichatdemo.controller;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.service.EmailConnectionService;
import jakarta.mail.MessagingException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/v1/api/email")
public class EmailConnectionController {
    private final EmailConnectionService email;

    public EmailConnectionController(EmailConnectionService email) {
        this.email = email;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        String address = email.connectedEmail(BaseContext.getCurrentUserName());
        return address == null ? Map.of("bound", false) : Map.of("bound", true, "email", address);
    }

    @PostMapping("/bind")
    public ResponseEntity<Map<String, Object>> bind(@RequestBody ConnectionForm form) {
        try {
            String address = email.connect(BaseContext.getCurrentUserName(), form.email(), form.authCode());
            return ResponseEntity.ok(Map.of("bound", true, "email", address));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("error", "站点邮箱连接暂不可用"));
        } catch (MessagingException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "无法登录 QQ 邮箱，请确认 SMTP 已开启、授权码有效"));
        }
    }

    @DeleteMapping("/bind")
    public Map<String, Object> unbind() {
        email.disconnect(BaseContext.getCurrentUserName());
        return Map.of("bound", false);
    }

    public record ConnectionForm(String email, String authCode) {
    }
}
