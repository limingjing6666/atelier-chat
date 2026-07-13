package codes.limingjing.aichatdemo.Controller;

import codes.limingjing.aichatdemo.Config.MongoChatMemoryStore;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Service.ChatSessionService;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 会话元数据 REST API。
 *
 * 路由（在 /v1/api/sessions 下）：
 *   POST   /                       新建一个会话，返回会话元数据
 *   GET    /?userId=xxx            列出该用户的所有会话，按更新时间倒序
 *   GET    /{id}                   查一个会话的元数据（不存在返回 404）
 *   GET    /{id}/message           查一个会话的完整历史消息（前端切会话时用）
 *   PATCH  /{id}                   改名（body: { "title": "..." }）
 *   DELETE /{id}                   删会话（同时删 chat_memories 里的消息）
 *
 * 数据流：
 *   前端 → Controller(这里) → ChatSessionService → MongoTemplate → chat_sessions collection
 *                                            ↘ MongoChatMemoryStore（仅查消息时用）
 *
 * 关于 userId：
 *   当前 demo 阶段 userId 写死成 "limingjing"，因为没有登录系统。
 *   等接登录后，前端从 token 拿 userId，传进来即可，不需要改后端代码。
 */
@RestController
@RequestMapping("/v1/api/sessions")
public class SessionController {

    /** 默认用户标识。接登录系统后这行可以删掉，前端会在 body / query 里带 userId */
    private static final String DEFAULT_USER_ID = "limingjing";

    @Autowired
    private ChatSessionService chatSessionService;

    /**
     * 复用现有的 MongoChatMemoryStore 读取历史消息。
     * 注意：这里只"读"，写入由 LangChain4j 在流式回复完成时自动完成。
     */
    @Autowired
    private MongoChatMemoryStore mongoChatMemoryStore;

    // ====================================================================
    // 1. 新建会话  POST /v1/api/sessions
    // ====================================================================
    /**
     * 创建一个新会话并返回元数据。
     *
     * 请求体（可选）：
     *   { "userId": "limingjing" }
     * 不传 body 或不传 userId 都会用默认值。
     *
     * 返回：
     *   200 + 完整的 ChatSession 文档（含自动生成的 id、createTime 等）
     *
     * 前端拿到 id 后：
     *   - 保存到 localStorage 作为"当前激活会话"
     *   - 用这个 id 调 /seq 流式对话
     */
    @PostMapping()
    public ChatSession createSession(@RequestBody(required = false) Map<String, String> body) {
        String userId = DEFAULT_USER_ID;
        if (body != null && body.get("userId") != null && !body.get("userId").isBlank()) {
            userId = body.get("userId");
        }
        return chatSessionService.create(userId);
    }

    // ====================================================================
    // 2. 列出会话  GET /v1/api/sessions?userId=xxx
    // ====================================================================
    /**
     * 列出指定用户的所有会话，按 updateTime 倒序（最新的在前）。
     *
     * 用于侧栏渲染。
     *
     * 查询参数：
     *   userId  可选，不传走默认 "limingjing"
     *
     * 返回：
     *   200 + ChatSession 数组（可能为空数组）
     */
    @GetMapping()
    public List<ChatSession> listSessions(
            @RequestParam(name = "userId", required = false, defaultValue = DEFAULT_USER_ID) String userId) {
        return chatSessionService.listByUser(userId);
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
     *
     * 主要用于：
     *   - 前端切会话前先校验"这个会话存不存在"
     *   - /seq 流完成时 touch() 之前先确认元数据存在
     */
    @GetMapping("/{id}")
    public ResponseEntity<ChatSession> getSession(@PathVariable("id") String id) {
        ChatSession session = chatSessionService.getById(id);
        if (session == null) {
            return ResponseEntity.notFound().build();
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
     * 路径里没用 /messages 是为了和已有 stub 路径保持一致，
     * 如果你想用复数，全局替换即可。
     *
     * 为什么不直接返回 ChatMemoryDocument（带 _id、messages 嵌套结构）：
     *   - 前端不需要 _id、嵌套结构
     *   - 拍平成 {role, content} 数组，前端处理更简单
     *   - 不暴露内部数据结构，将来换存储后端不需要改前端
     */
    @GetMapping("/{id}/message")
    public ResponseEntity<List<Map<String, String>>> getMessages(@PathVariable("id") String id) {
        // 先校验 session 存在
        ChatSession session = chatSessionService.getById(id);
        if (session == null) {
            return ResponseEntity.notFound().build();
        }

        // 从 MongoChatMemoryStore 拿原始消息
        // 这里返回的 List 是 LangChain4j 的 ChatMessage 多态对象
        List<ChatMessage> messages = mongoChatMemoryStore.getMessages(id);

        // 转换成前端友好的扁平结构
        List<Map<String, String>> result = new ArrayList<>();
        for (ChatMessage msg : messages) {
            Map<String, String> entry = new HashMap<>();
            if (msg instanceof UserMessage userMsg) {
                entry.put("role", "user");
                entry.put("content", userMsg.singleText());
            } else if (msg instanceof AiMessage aiMsg) {
                entry.put("role", "ai");
                entry.put("content", aiMsg.text());
            }
            // SystemMessage / ToolMessage 暂不返回给前端
            result.add(entry);
        }
        return ResponseEntity.ok(result);
    }

    // ====================================================================
    // 5. 改名  PATCH /v1/api/sessions/{id}
    // ====================================================================
    /**
     * 用户主动改会话标题。
     *
     * 请求体：
     *   { "title": "Spring Boot 启动报错" }
     *
     * 返回：
     *   200 + { "success": true }
     *   400 如果 title 为空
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
        chatSessionService.rename(id, title.trim());
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ====================================================================
    // 6. 删除会话  DELETE /v1/api/sessions/{id}
    // ====================================================================
    /**
     * 删除会话。需要两步：
     *   1. 删 chat_sessions 里的元数据
     *   2. 联动删 chat_memories 里的消息（避免孤儿数据）
     *
     * 返回：
     *   200 + { "success": true }   删成功
     *   404                          id 不存在
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable("id") String id) {
        boolean deleted = chatSessionService.delete(id);
        if (!deleted) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of("success", true));
    }
}