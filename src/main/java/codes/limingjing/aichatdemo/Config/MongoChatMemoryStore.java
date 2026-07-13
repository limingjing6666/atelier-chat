package codes.limingjing.aichatdemo.Config;


import codes.limingjing.aichatdemo.Pojo.ChatMemoryDocument;
import codes.limingjing.aichatdemo.Pojo.ChatMessageDocument;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 聊天记忆的 MongoDB 存储实现。
 *
 * LangChain4j 提供了一个 ChatMemoryStore 接口：
 *   - List<ChatMessage> getMessages(Object memoryId)
 *   - void updateMessages(Object memoryId, List<ChatMessage> messages)
 *   - void deleteMessages(Object memoryId)
 *
 * 默认实现是 InMemoryChatMemoryStore（内存，进程重启就丢失）。
 * 我们实现这个接口，把消息持久化到 MongoDB 里。
 *
 * 实现思路：
 *   memoryId  →  作为 MongoDB 文档的主键（_id）
 *   messages  →  作为文档里的 messages 数组字段
 *
 * 每次 LangChain4j 需要读记忆，就调 getMessages(memoryId)；
 * 每次 LangChain4j 需要存记忆，就调 updateMessages(memoryId, messages)。
 */
@Component   // 注册成 Spring Bean，Spring 会自动注入 MongoTemplate
public class MongoChatMemoryStore implements ChatMemoryStore {

    /** Spring Data MongoDB 的核心工具类，提供 CRUD 方法 */
    @Autowired
    private MongoTemplate mongoTemplate;

    /** MongoDB 集合名，对应 @Document(collection = "chat_memories") */
    private static final String COLLECTION = "chat_memories";

    /**
     * 根据 memoryId 读取一段对话的全部历史消息。
     *
     * 调用时机：LangChain4j 在每次大模型调用前，把这个 memoryId 对应的历史消息拼到 prompt 里。
     *
     * @param memoryId 对话 ID（来自 @MemoryId 注解）
     * @return 消息列表；如果没有这个 memoryId 的记录，返回空列表
     */
    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        // 构造查询：_id = memoryId
        Query query = Query.query(Criteria.where("_id").is(memoryId.toString()));

        // 从 chat_memories 集合里查一条记录，转成 ChatMemoryDocument
        ChatMemoryDocument doc = mongoTemplate.findOne(query, ChatMemoryDocument.class, COLLECTION);

        // 没找到就返回空列表
        if (doc == null) {
            return new ArrayList<>();
        }

        // 找到就还原成 LangChain4j 的消息列表
        return doc.toChatMessages();
    }

    /**
     * 用最新的消息列表覆盖某个 memoryId 的全部消息。
     *
     * 调用时机：LangChain4j 在大模型回复后，会把"用户输入 + AI 回复"追加到记忆里，
     * 然后调用本方法全量覆盖写入。
     *
     * 注意：这里用 upsert（不存在则插入，存在则更新）。
     *
     * @param memoryId 对话 ID
     * @param messages 这个对话最新的完整消息列表
     */
    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        // 同样用 _id 作为查询条件
        Query query = Query.query(Criteria.where("_id").is(memoryId.toString()));

        // 把 LangChain4j 的消息列表转换成 MongoDB 文档列表
        List<ChatMessageDocument> messageDocs = new ArrayList<>();
        for (ChatMessage msg : messages) {
            messageDocs.add(ChatMessageDocument.from(msg));
        }

        // 构造更新：设置 _id 字段 + messages 数组字段
        Update update = new Update()
                .set("_id", memoryId.toString())
                .set("messages", messageDocs);

        // upsert = 不存在就插入，存在就更新
        mongoTemplate.upsert(query, update, ChatMemoryDocument.class, COLLECTION);
    }

    /**
     * 删除某个 memoryId 对应的整段对话记忆。
     *
     * 调用时机：用户主动删除历史对话时（如果你做了这个功能）。
     * 当前 demo 没有主动调用，但接口必须实现。
     *
     * @param memoryId 要删除的对话 ID
     */
    @Override
    public void deleteMessages(Object memoryId) {
        Query query = Query.query(Criteria.where("_id").is(memoryId.toString()));
        mongoTemplate.remove(query, ChatMemoryDocument.class, COLLECTION);
    }
}