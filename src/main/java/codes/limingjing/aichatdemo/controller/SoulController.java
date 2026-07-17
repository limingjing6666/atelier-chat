package codes.limingjing.aichatdemo.controller;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.pojo.AgentSoul;
import codes.limingjing.aichatdemo.service.AgentSoulService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/api/souls")
public class SoulController {

    @Autowired
    private AgentSoulService agentSoulService;

    private String currentUsernameOrThrow() {
        String username = BaseContext.getCurrentUserName();
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("未登录或会话已失效");
        }
        return username;
    }

    @PostMapping()
    public AgentSoul createSoul(@RequestBody Map<String, String> body) {
        String username = currentUsernameOrThrow();
        String name = body.get("name");
        String content = body.get("content");
        if (name == null || name.isBlank() || content == null || content.isBlank()) {
            throw new IllegalArgumentException("name 和 content 不能为空");
        }
        return agentSoulService.create(username, name, content);
    }

    @GetMapping()
    public List<AgentSoul> listSouls() {
        String username = currentUsernameOrThrow();
        return agentSoulService.listByUser(username);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AgentSoul> getSoul(@PathVariable("id") String id) {
        AgentSoul soul = agentSoulService.getById(id);
        if (soul == null) {
            return ResponseEntity.notFound().build();
        }
        String username = currentUsernameOrThrow();
        if (!username.equals(soul.getUserName())) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(soul);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateSoul(
            @PathVariable("id") String id,
            @RequestBody Map<String, String> body) {
        AgentSoul soul = agentSoulService.getById(id);
        if (soul == null) {
            return ResponseEntity.notFound().build();
        }
        String username = currentUsernameOrThrow();
        if (!username.equals(soul.getUserName())) {
            return ResponseEntity.status(403).build();
        }

        String name = body.get("name");
        String content = body.get("content");
        agentSoulService.update(id, name, content);

        return ResponseEntity.ok(Map.of("success", true));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteSoul(@PathVariable("id") String id) {
        AgentSoul soul = agentSoulService.getById(id);
        if (soul == null) {
            return ResponseEntity.notFound().build();
        }
        String username = currentUsernameOrThrow();
        if (!username.equals(soul.getUserName())) {
            return ResponseEntity.status(403).build();
        }

        boolean deleted = agentSoulService.delete(id);
        if (!deleted) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of("success", true));
    }
}
