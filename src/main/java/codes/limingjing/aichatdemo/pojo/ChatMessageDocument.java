package codes.limingjing.aichatdemo.pojo;


import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MongoDB 中存的一条聊天消息的文档结构。
 *
 * 每一个对象对应 MongoDB 集合里 messages 数组中的一个子文档，例如：
 * {
 *   "role": "user",
 *   "content": "你好"
 * }
 *
 * 字段说明：
 * - role   : 消息角色，固定是 "user" / "ai" / "system" 三种之一
 *            user   = 用户输入的消息
 *            ai     = 大模型回复的消息
 *            system = 系统提示词（一般不会出现，除非你自己加了）
 *
 * - content: 消息的文本内容
 *
 * Lombok 注解说明：
 * - @Data           : 自动生成 getter / setter / toString / equals / hashCode
 * - @AllArgsConstructor : 自动生成全参数构造方法
 * - @NoArgsConstructor  : 自动生成无参构造方法（Spring Data 反序列化需要）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ChatMessageDocument {
    /** 消息角色：user / ai / system */
    private String role;

    /** 消息文本内容 */
    private String content;

    /**
     * 把 LangChain4j 的 ChatMessage 对象转换成 MongoDB 文档对象。
     *
     * LangChain4j 内部用多态类（UserMessage / AiMessage / SystemMessage 等）
     * 表示不同角色，但 MongoDB 是无结构的，所以我们把类型信息压平成一个
     * "role" 字符串字段保存。
     *
     * @param msg LangChain4j 的消息对象
     * @return 转换后的 MongoDB 文档对象
     */
    public static ChatMessageDocument from(ChatMessage msg) {
        String role;
        String content;

        // instanceof 判断消息的真实类型，然后提取文本
        if (msg instanceof UserMessage) {
            role = "user";
            content = ((UserMessage) msg).singleText();
        } else if (msg instanceof AiMessage) {
            role = "ai";
            content = ((AiMessage) msg).text();
        } else if (msg instanceof SystemMessage) {
            role = "system";
            content = ((SystemMessage) msg).text();
        } else {
            // 其他类型（ToolMessage 等）兜底按 user 处理
            role = "user";
            content = msg.toString();
        }
        return new ChatMessageDocument(role, content);
    }
}