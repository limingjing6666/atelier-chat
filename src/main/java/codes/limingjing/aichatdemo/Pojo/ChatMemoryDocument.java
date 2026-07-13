package codes.limingjing.aichatdemo.Pojo;


import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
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
     * 这个对话下的所有消息，按时间顺序排列。
     * 每条消息用 ChatMessageDocument 表示（role + content）。
     */
    private List<ChatMessageDocument> messages = new ArrayList<>();

    /**
     * 把 MongoDB 里存的 List<ChatMessageDocument>
     * 还原成 LangChain4j 需要的 List<ChatMessage>。
     *
     * 反向过程：根据 role 字符串判断消息类型，
     * 分别还原成 UserMessage / AiMessage / SystemMessage。
     *
     * @return 还原后的 LangChain4j 消息列表（如果 messages 是 null，返回空列表）
     */
    public List<ChatMessage> toChatMessages() {
        List<ChatMessage> result = new ArrayList<>();
        if (messages == null) {
            return result;
        }
        for (ChatMessageDocument doc : messages) {
            // 防御性：跳过 content 为 null 或空的消息。
            // 历史原因：早期测试或某些边界情况可能写入了 null content。
            // LangChain4j 的 AiMessage 构造器不允许 null text，遇到会抛异常导致整段历史读不出来。
            // 空消息本来对对话上下文也没意义，直接丢。
            if (doc.getContent() == null || doc.getContent().isEmpty()) {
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