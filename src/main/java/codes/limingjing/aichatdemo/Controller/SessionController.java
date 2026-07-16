package codes.limingjing.aichatdemo.Controller;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.Config.MongoChatMemoryStore;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Service.ChatSessionService;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 会话元数据 REST API。
 *
 * 路由（在 /v1/api/sessions 下）：
 *   POST   /                       新建一个会话，返回会话元数据
 *   GET    /                       列出当前用户的所有会话，按更新时间倒序
 *   GET    /{id}                   查一个会话的元数据（不存在返回 404）
 *   GET    /{id}/message           查一个会话的完整历史消息（前端切会话时用）
 *   PATCH  /{id}                   改名（body: { "title": "..." }）
 *   DELETE /{id}                   删会话（同时删 chat_memories 里的消息）
 *
 * 数据流：
 *   前端 → Controller(这里) → ChatSessionService → MongoTemplate → chat_sessions collection
 *                                            ↘ MongoChatMemoryStore（仅查消息时用）
 *
 * 关于身份认证：
 *   所有 endpoint 都从 JwtTokenInterceptor 走过，
 *   拦截器把当前用户名写入 BaseContext（ThreadLocal）。
 *   这里统一调 BaseContext.getCurrentUserName() 取，
 *   不再接受前端传 userId / username 之类的参数（避免前端伪造身份）。
 *
 *   如果取出来是 null，说明拦截器没拦住这个请求（配置错误），
 *   直接 401 让前端重新登录。
 */
@RestController
@RequestMapping("/v1/api/sessions")
@Slf4j
public class SessionController {

    @Autowired
    private ChatSessionService chatSessionService;

    /**
     * 复用现有的 MongoChatMemoryStore 读取历史消息。
     * 注意：这里只"读"，写入由 LangChain4j 在流式回复完成时自动完成。
     */
    @Autowired
    private MongoChatMemoryStore mongoChatMemoryStore;

    /**
     * 从 ThreadLocal 取当前登录的用户名。
     * 取不到说明拦截器没覆盖到这个请求路径（配置 bug），抛 401 兜底。
     */
    private String currentUsernameOrThrow() {
        String username = BaseContext.getCurrentUserName();
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("未登录或会话已失效");
        }
        return username;
    }

    // ====================================================================
    // 1. 新建会话  POST /v1/api/sessions
    // ====================================================================
    /**
     * 为当前登录用户新建一个会话。
     *
     * 请求体：忽略（用户名从 ThreadLocal 拿，不接受前端传入）
     * 返回：
     *   200 + 完整的 ChatSession 文档（含自动生成的 id、createTime 等）
     *
     * 前端拿到 id 后：
     *   - 保存到 localStorage 作为"当前激活会话"
     *   - 用这个 id 调 /seq 流式对话
     */
    @PostMapping()
    public ChatSession createSession(@RequestParam(required = false) String soulId) {
        String username = currentUsernameOrThrow();
        return chatSessionService.create(username, soulId);
    }

    // ====================================================================
    // 2. 列出会话  GET /v1/api/sessions
    // ====================================================================
    /**
     * 列出当前用户的所有会话，按 updateTime 倒序（最新的在前）。
     *
     * 用于侧栏渲染。不接受 userId 参数：永远返回"我"的会话。
     *
     * 返回：200 + ChatSession 数组（可能为空）
     */
    @GetMapping()
    public List<ChatSession> listSessions() {
        String username = currentUsernameOrThrow();
        return chatSessionService.listByUser(username);
    }

    // ====================================================================
    // 3. 查元数据  GET /v1/api/sessions/{id}
    // ====================================================================
    /**
     * 按 id 查一条会话元数据。
     *
     * 返回：
     *   200 + ChatSession
     *   404 如果 id 不存在
     *   403 如果这个会话不属于当前用户
     */
    @GetMapping("/{id}")
    public ResponseEntity<ChatSession> getSession(@PathVariable("id") String id) {
        ChatSession session = chatSessionService.getById(id);
        if (session == null) {
            return ResponseEntity.notFound().build();
        }
        // 归属校验：别人的会话不能看
        String username = currentUsernameOrThrow();
        if (!username.equals(session.getUserName())) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(session);
    }

    // ====================================================================
    // 4. 查历史消息  GET /v1/api/sessions/{id}/message
    // ====================================================================
    /**
     * 取一个会话的完整历史消息。
     *
     * 返回格式（前端友好）：
     *   [
     *     { "role": "user", "content": "你好" },
     *     { "role": "ai",   "content": "你好！有什么可以帮你？" },
     *     ...
     *   ]
     *
     * 注意 URL 是 /message（单数），跟 ChatSession 的 messages 字段名一致。
     */
    @GetMapping("/{id}/message")
    public ResponseEntity<List<Map<String, String>>> getMessages(@PathVariable("id") String id) {
        ChatSession session = chatSessionService.getById(id);
        if (session == null) {
            return ResponseEntity.notFound().build();
        }
        // 归属校验：别人的会话不能读历史
        String username = currentUsernameOrThrow();
        if (!username.equals(session.getUserName())) {
            return ResponseEntity.status(403).build();
        }

        List<ChatMessage> messages = mongoChatMemoryStore.getMessages(id);
        List<Map<String, String>> result = new ArrayList<>();
        for (ChatMessage msg : messages) {
            Map<String, String> entry = new HashMap<>();
            if (msg instanceof UserMessage userMsg) {
                entry.put("role", "user");
                String content = userMsg.singleText();
                // Strip the RAG context injected by LangChain4j before sending to frontend
                if (content.contains("Answer using the following information:")) {
                    content = content.substring(0, content.indexOf("Answer using the following information:")).trim();
                }
                entry.put("content", content);
            } else if (msg instanceof AiMessage aiMsg) {
                if (aiMsg.text() != null && !aiMsg.text().trim().isEmpty()) {
                    entry.put("role", "ai");
                    entry.put("content", aiMsg.text());
                } else {
                    continue; // 跳过仅包含工具调用的无文本消息
                }
            } else {
                continue; // 跳过 ToolExecutionResultMessage 等其他系统消息
            }
            result.add(entry);
        }
        return ResponseEntity.ok(result);
    }

    // ====================================================================
    // 5. 改名  PATCH /v1/api/sessions/{id}
    // ====================================================================
    /**
     * 当前用户改自己的会话标题。
     *
     * 请求体：{ "title": "Spring Boot 启动报错" }
     * 返回：
     *   200 + { "success": true }
     *   400 如果 title 为空
     *   403 如果不属于当前用户
     *   404 如果会话不存在
     */
    @PatchMapping("/{id}")
    public ResponseEntity<Map<String, Object>> rename(
            @PathVariable("id") String id,
            @RequestBody Map<String, String> body) {
        String title = body.get("title");
        if (title == null || title.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", "title 不能为空"
            ));
        }
        ChatSession session = chatSessionService.getById(id);
        if (session == null) {
            return ResponseEntity.notFound().build();
        }
        String username = currentUsernameOrThrow();
        if (!username.equals(session.getUserName())) {
            return ResponseEntity.status(403).build();
        }
        chatSessionService.rename(id, title.trim());
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ====================================================================
    // 6. 删除会话  DELETE /v1/api/sessions/{id}
    // ====================================================================
    /**
     * 当前用户删自己的会话。需要两步：
     *   1. 删 chat_sessions 里的元数据
     *   2. 联动删 chat_memories 里的消息（避免孤儿数据）
     *
     * 返回：
     *   200 + { "success": true }   删成功
     *   403                          不属于当前用户
     *   404                          id 不存在
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable("id") String id) {
        ChatSession session = chatSessionService.getById(id);
        if (session == null) {
            return ResponseEntity.notFound().build();
        }
        String username = currentUsernameOrThrow();
        if (!username.equals(session.getUserName())) {
            return ResponseEntity.status(403).build();
        }
        boolean deleted = chatSessionService.delete(id);
        if (!deleted) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ====================================================================
    // 8. 上传会话专属附件
    // ====================================================================
    @Autowired
    private codes.limingjing.aichatdemo.Service.SessionDocumentService sessionDocumentService;

    @PostMapping("/{sessionId}/files")
    public ResponseEntity<?> uploadSessionFile(@PathVariable("sessionId") String sessionId,
                                               @RequestParam("file") MultipartFile file) {
        String username = currentUsernameOrThrow();
        ChatSession session = chatSessionService.getById(sessionId);
        if (session == null || !username.equals(session.getUserName())) {
            return ResponseEntity.status(403).body("无权操作此会话");
        }

        try {
            codes.limingjing.aichatdemo.Pojo.SessionDocument doc = sessionDocumentService.processAndSave(sessionId, username, file);
            return ResponseEntity.ok(doc);
        } catch (Exception e) {
            log.error("上传会话附件失败", e);
            return ResponseEntity.badRequest().body("解析失败: " + e.getMessage());
        }
    }
}