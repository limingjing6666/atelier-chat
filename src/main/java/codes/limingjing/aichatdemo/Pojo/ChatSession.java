package codes.limingjing.aichatdemo.Pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * 聊天会话元数据(对应 MongoDB 里的一条文档)。
 *
 * 与 chat_memories 集合的关系：
 *   chat_sessions._id  =  chat_memories._id  =  LangChain4j 的 @MemoryId
 *
 * 也就是说，sessionId 同时也是 memoryId，三者完全等价。
 * 这样设计的好处：
 *   - 不需要"按 sessionId 查 messages"的关联查询
 *   - 删除会话 = 删 chat_sessions 一行 + 删 chat_memories 一行，逻辑简单
 *   - MongoDB 的 _id 自带索引，查询 / 写入都极快
 *
 * 文档结构示例：
 * {
 *   "_id":          "limingjing-aB3xY9",
 *   "userName":     "limingjing",
 *   "title":        "Spring Boot 启动报错",
 *   "createTime":   ISODate("2026-07-13T..."),
 *   "updateTime":   ISODate("2026-07-13T..."),
 *   "messageCount": 12,
 *   "preview":      "你先试一下 mvn clean..."
 * }
 *
 * 字段说明：
 *   id           会话 ID，同时是 memoryId，前端用它调 /seq
 *   userId       用户标识（暂时写死成 "limingjing"，以后接登录再换）
 *   title        会话标题，默认取首条 user 消息前 30 字，用户可改
 *   createTime   创建时间
 *   updateTime   最近一次消息完成时间（用于侧栏排序）
 *   messageCount 累计消息条数（user + ai 各算一条）
 *   preview      最后一条 AI 回复的前 50 字摘要（侧栏副标题用）
 *
 * Lombok 注解：
 *   @Data               自动生成 getter / setter / toString / equals / hashCode
 *   @AllArgsConstructor 全参构造（方便测试用）
 *   @NoArgsConstructor  无参构造（Spring Data 反序列化需要）
 *
 * Spring Data MongoDB 注解：
 *   @Document(collection = "chat_sessions")
 *       告诉 Spring Data：这个类对应 MongoDB 里名叫 "chat_sessions" 的 collection。
 *   @Id
 *       标注在主键字段上，MongoDB 默认主键字段名是 "_id"。
 *       因为 Lombok 的 @Data 自动生成的 getter 是 getId()，
 *       Spring Data 会把 id 字段映射成 _id 字段。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "chat_sessions")
public class ChatSession {

    /** 会话 ID，前端用它调 /seq，后端用它当 @MemoryId，建议格式：<userName>-<6位随机> */
    @Id
    private String id;

    /**
     * 所属用户名。
     * 取自 BaseContext.getCurrentUserName()（由 JwtTokenInterceptor 写入）。
     * MongoDB 里字段名 userName（与 Java 字段同名，Spring Data 默认映射）。
     */
    private String userName;

    /** 会话标题，侧栏主显示用。默认取首条 user 消息前 30 字 */
    private String title;

    /** 创建时间，新建会话时填一次 */
    private Date createTime;

    /** 最近一次消息完成时间，每次 /seq 流结束更新一次（用于排序） */
    private Date updateTime;

    /** 累计消息条数（user + ai 各算一条） */
    private int messageCount;

    /** 最后一条 AI 回复的前 50 字摘要，侧栏副标题用 */
    private String preview;

    /** 绑定的 Agent Soul ID。如果为空，则使用默认的系统提示词。创建后不可更改。 */
    private String soulId;
}