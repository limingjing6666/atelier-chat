package codes.limingjing.aichatdemo.pojo;


import dev.langchain4j.data.message.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

/**
 * MongoDB 中存的一段对话记忆的文档结构。
 *
 * 一个 memoryId 对应一段对话的完整历史，例如：
 * {
 *   "_id": "user001",
 *   "messages": [
 *     { "role": "user", "content": "我是小李" },
 *     { "role": "ai",   "content": "你好小李" },
 *     { "role": "user", "content": "我叫什么" },
 *     { "role": "ai",   "content": "你叫小李" }
 *   ]
 * }
 *
 * 关键注解：
 * - @Document(collection = "chat_memories")
 *     表示这个类对应 MongoDB 里名为 "chat_memories" 的集合（collection）。
 *
 * - @Id
 *     标注在 memoryId 上，告诉 Spring Data 这是文档的主键。
 *     MongoDB 默认主键字段叫 "_id"，所以 memoryId 的值会存在 _id 字段里。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "chat_memories")
public class ChatMemoryDocument {

    /**
     * 主键，同时是对话的 ID（来自 LangChain4j 的 @MemoryId 注解）。
     * 比如同一用户 "user001" 的所有对话历史都存在这一个文档里。
     */
    @Id
    private String memoryId;

    /**
     * 新版 JSON 存储字段，替代手动解析的 messages 列表
     * 完美支持 ToolCall、图片得多模态复杂消息。
     */
    private String messagesJson;

    /**
     * 这个对话下的所有消息，按时间顺序排列。
     * 每条消息用 ChatMessageDocument 表示（role + content）。
     * (兼容老数据)
     */
    private List<ChatMessageDocument> messages = new ArrayList<>();

    /**
     * 把 MongoDB 里存的数据
     * 还原成 LangChain4j 需要的 List<ChatMessage>。
     *
     * @return 还原后的 LangChain4j 消息列表（如果 messages 是 null，返回空列表）
     */
    public List<ChatMessage> toChatMessages() {
        // 优先使用新版的 JSON 解析（完美支持 ToolCall）
        if (messagesJson != null && !messagesJson.isEmpty()) {
            List<ChatMessage> parsed = new ArrayList<>(ChatMessageDeserializer.messagesFromJson(messagesJson));
            // 过滤掉 JSON 中可能已经存在的脏数据（无文本且无工具调用的空 AiMessage）
            parsed.removeIf(msg -> {
                if (msg instanceof AiMessage) {
                    AiMessage ai = (AiMessage) msg;
                    boolean noText = ai.text() == null || ai.text().trim().isEmpty();
                    boolean noToolCalls = ai.toolExecutionRequests() == null || ai.toolExecutionRequests().isEmpty();
                    return noText && noToolCalls;
                }
                return false;
            });
            return parsed;
        }

        // 兜底兼容老版本手动解析逻辑
        List<ChatMessage> result = new ArrayList<>();
        if (messages == null) {
            return result;
        }
        for (ChatMessageDocument doc : messages) {
            if (doc.getContent() == null || doc.getContent().trim().isEmpty()) {
                continue;
            }
            switch (doc.getRole()) {
                case "user":
                    result.add(new UserMessage(doc.getContent()));
                    break;
                case "ai":
                    result.add(new AiMessage(doc.getContent()));
                    break;
                case "system":
                    result.add(new SystemMessage(doc.getContent()));
                    break;
                // 其他 role 忽略不处理
            }
        }
        return result;
    }
}