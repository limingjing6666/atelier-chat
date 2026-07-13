package codes.limingjing.aichatdemo.Service;

import codes.limingjing.aichatdemo.Config.MongoChatMemoryStore;
import codes.limingjing.aichatdemo.Pojo.ChatSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * 会话元数据的 CRUD 服务。
 *
 * 这层只负责"会话列表"这件事（标题、时间、计数），不负责消息内容。
 * 消息内容在 MongoChatMemoryStore 里、由 LangChain4j 自动管理。
 *
 * 调用关系：
 *   Controller → ChatSessionService（这里） → MongoTemplate → chat_sessions collection
 *                              ↓
 *                          MongoChatMemoryStore（删除会话时联动）
 *
 * MongoTemplate 速查表（你后面写别的地方也会用到）：
 *
 *   // 增
 *   mongoTemplate.insert(doc, COLLECTION);                        // 插入新文档（_id 重复会抛异常）
 *   mongoTemplate.upsert(query, update, Class, COLLECTION);       // 不存在则插入，存在则更新
 *
 *   // 查
 *   mongoTemplate.findOne(query, ChatSession.class, COLLECTION);  // 查一条
 *   mongoTemplate.find(query, ChatSession.class, COLLECTION);     // 查多条
 *
 *   // 改
 *   mongoTemplate.updateFirst(query, update, Class, COLLECTION);  // 改第一条匹配的
 *   mongoTemplate.upsert(query, update, Class, COLLECTION);       // 不存在则插入，存在则更新
 *
 *   // 删
 *   mongoTemplate.remove(query, Class, COLLECTION);               // 删所有匹配的
 *
 *   // 排序
 *   Query.query(Criteria.where("userName").is(x)).with(Sort.by(Sort.Direction.DESC, "updateTime"))
 */
@Service
public class ChatSessionService {

    /** MongoDB 集合名，必须和 @Document(collection = "...") 里的名字一致 */
    private static final String COLLECTION = "chat_sessions";

    /**
     * Spring Data MongoDB 的核心工具。
     * MongoTemplate 比 MongoRepository 更灵活，可以执行任意 MongoDB 命令，
     * 这里我们沿用项目里 MongoChatMemoryStore 的风格（不用 Repository）。
     */
    @Autowired
    private MongoTemplate mongoTemplate;

    /**
     * 复用现有的记忆存储。
     * 删除会话时需要联动调它的 deleteMessages() 把 chat_memories 里的消息也删掉，
     * 否则会留下孤儿消息数据。
     */
    @Autowired
    private MongoChatMemoryStore mongoChatMemoryStore;

    // ====================================================================
    // 1. 新建会话
    // ====================================================================

    /**
     * 创建一个新会话，生成 sessionId 并写入 chat_sessions。
     *
     * sessionId 格式：<username>-<8位UUID去横线>
     * 例：limingjing-aB3f9c2d
     *
     * 这个 ID 同时也是 memoryId（前端拿到后调 /seq?sessionId=...），
     * 必须保证全局唯一且可读，所以选了"用户名 + 随机串"的折中方案。
     *
     * @param username 用户名（来自 BaseContext.getCurrentUserName()）
     * @return 新建好的 ChatSession 文档（带生成的 id 和时间戳）
     */
    public ChatSession create(String username) {
        ChatSession session = new ChatSession();

        // 生成 sessionId：username + 8 位随机串
        // 8 位 = 2^32 ≈ 42 亿种组合，单用户下碰撞概率极低（生日悖论 ~65k 才有可能）
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        session.setId(username + "-" + suffix);

        session.setUserName(username);
        session.setTitle("新会话");              // 默认标题，发了第一条消息后会被自动改名
        session.setCreateTime(new Date());        // 创建时间
        session.setUpdateTime(new Date());        // 初始 updateTime = createTime
        session.setMessageCount(0);               // 一条消息都没有
        session.setPreview("");                   // 没有预览

        // insert() 会真正写入 MongoDB，如果 _id 已存在会抛 DuplicateKeyException
        return mongoTemplate.insert(session, COLLECTION);
    }

    // ====================================================================
    // 2. 查一个会话
    // ====================================================================

    /**
     * 根据 sessionId 查一条会话。
     *
     * 用于：
     *   - 前端切会话时校验"这个会话存不存在"
     *   - /seq 流结束时 touch() 之前确认元数据存在
     *
     * @param sessionId 会话 ID
     * @return 查到的 ChatSession；不存在返回 null
     */
    public ChatSession getById(String sessionId) {
        // 构造查询条件：_id = sessionId
        // 注意：在 MongoDB 里字段名是 _id，在 Java 里是 id（@Id 注解负责映射）
        Query query = Query.query(Criteria.where("_id").is(sessionId));

        // findOne 返回第一条匹配的，没有就 null
        return mongoTemplate.findOne(query, ChatSession.class, COLLECTION);
    }

    // ====================================================================
    // 3. 查某用户的所有会话（按更新时间倒序）
    // ====================================================================

    /**
     * 列出一个用户的所有会话，按 updateTime 倒序（最新的在最前面）。
     *
     * 用于前端侧栏渲染。
     *
     * @param username 用户名（来自 BaseContext）
     * @return 会话列表，可能为空（用户还没有任何会话时）
     */
    public List<ChatSession> listByUser(String username) {
        // 第一步：构造查询条件 userName = xxx
        Query query = Query.query(Criteria.where("userName").is(username));

        // 第二步：加排序 .with(Sort.by(...))
        // Sort.Direction.DESC = 倒序；"updateTime" = 按这个字段排
        query.with(Sort.by(Sort.Direction.DESC, "updateTime"));

        // find 返回 List，多条匹配；空集合返回 [] 而不是 null
        return mongoTemplate.find(query, ChatSession.class, COLLECTION);
    }

    // ====================================================================
    // 4. 更新会话（流完成时调用）
    // ====================================================================

    /**
     * 流式对话完成时调用，更新会话的"最近活跃时间、消息计数、最后一条预览"。
     *
     * 调用时机：Controller 的 /seq 里 onCompleteResponse 钩子里。
     *
     * 用 $inc 让 MongoDB 自己把 messageCount + 2（user 一条 + ai 一条），
     * 比 Java 端"读出来 + 2 再写回去"安全（并发场景下不会丢更新）。
     *
     * @param sessionId  会话 ID
     * @param newPreview 最后一条 AI 回复的预览（截前 50 字）
     */
    public void touch(String sessionId, String newPreview) {
        Query query = Query.query(Criteria.where("_id").is(sessionId));

        // Update 对象：描述要修改哪些字段
        // $inc: 自增；$set: 直接设值
        Update update = new Update()
                .inc("messageCount", 2)                   // 每次对话 +2（user + ai）
                .set("updateTime", new Date())            // 刷新活动时间，用于排序
                .set("preview", truncate(newPreview, 50)); // 预览截前 50 字

        // updateFirst：只改第一条匹配的；如果没找到不会报错（但也不会插入）
        // 想要"找不到就插入"用 upsert(query, update, ...)
        mongoTemplate.updateFirst(query, update, ChatSession.class, COLLECTION);
    }

    // ====================================================================
    // 5. 自动改标题（首条消息时）
    // ====================================================================

    /**
     * 当用户发出第一条消息时，根据消息内容生成一个简短的标题。
     *
     * 规则：去掉换行 → 截前 30 字 → 超过 30 字加 "..."
     *
     * 为什么这么简陋：MVP 阶段够用。
     * 升级路径：以后可以调一次 LLM 让它"用 5 个字总结这段对话"生成更好的标题。
     *
     * @param sessionId   会话 ID
     * @param userMessage 用户的第一条消息（用于派生标题）
     */
    public void autoTitleFromFirstMessage(String sessionId, String userMessage) {
        // 派生标题
        String title = truncate(userMessage.replace("\n", " ").trim(), 30);

        // 如果派生出来是空的（消息只有空白字符），保持原标题
        if (title.isEmpty()) {
            return;
        }

        Query query = Query.query(Criteria.where("_id").is(sessionId));
        Update update = new Update().set("title", title);
        mongoTemplate.updateFirst(query, update, ChatSession.class, COLLECTION);
    }

    // ====================================================================
    // 6. 用户主动改名
    // ====================================================================

    /**
     * 用户在侧栏里编辑会话标题时调用。
     *
     * @param sessionId 会话 ID
     * @param newTitle 新标题
     */
    public void rename(String sessionId, String newTitle) {
        Query query = Query.query(Criteria.where("_id").is(sessionId));
        Update update = new Update().set("title", newTitle);
        mongoTemplate.updateFirst(query, update, ChatSession.class, COLLECTION);
    }

    // ====================================================================
    // 7. 删除会话
    // ====================================================================

    /**
     * 删除会话。需要两步：
     *   1. 删 chat_sessions 里的元数据
     *   2. 调 MongoChatMemoryStore.deleteMessages() 删 chat_memories 里的消息
     *
     * 注意：这里开启了 @Transactional 保证操作原子性。
     * （前提：MongoDB 需要配置为副本集或分片集群，单节点会报错）。
     *
     * @param sessionId 要删除的会话 ID
     * @return 是否真的删了一条（false 说明 sessionId 本来就不存在）
     */
   @Transactional
    public boolean delete(String sessionId) {
        // 第一步：删元数据
        Query query = Query.query(Criteria.where("_id").is(sessionId));
        var result = mongoTemplate.remove(query, ChatSession.class, COLLECTION);

        // remove() 返回 DeleteResult，里面有 getDeletedCount()
        boolean deleted = result.getDeletedCount() > 0;

        // 第二步：联动删消息（不管元数据删没删到，都尝试一下）
        // 因为 deleteMessages 内部也是按 _id 删，删不到也无所谓
        if (deleted) {
            mongoChatMemoryStore.deleteMessages(sessionId);
        }

        return deleted;
    }



    // ====================================================================
    // 8. 批量清理空会话
    // ====================================================================

    /**
     * 清理某个用户的所有"空会话"（messageCount == 0）。
     *
     * 当前主要被 StartupCleanup 调用。
     * 早期版本 bug 会在 chat_sessions 里留空记录，前端懒加载修好后，
     * 这个清理就成了一次性维护任务。
     *
     * 实现：find 出所有空会话的 id 列表，再复用 delete() 方法逐个删除。
     * delete() 内部会同时清 chat_memories，保证数据一致性。
     *
     * @param username 要清理的用户名
     * @return 删掉了多少条
     */
    public int cleanupEmptySessions(String username) {
        Query findEmpty = Query.query(
                Criteria.where("userName").is(username)
                        .and("messageCount").is(0)
        );
        List<ChatSession> emptySessions = mongoTemplate.find(findEmpty, ChatSession.class, COLLECTION);

        if (emptySessions.isEmpty()) {
            return 0;
        }

        int deleted = 0;
        for (ChatSession session : emptySessions) {
            if (delete(session.getId())) {
                deleted++;
            }
        }
        return deleted;
    }

    // ====================================================================
    // 工具方法
    // ====================================================================

    /**
     * 把字符串截断到 maxLen 个字符，超出加 "..."。
     * 用 String.length() 是按 char 计数（中文也算 1 个），对中文够用。
     * 如果要严格按"显示宽度"截断（中文算 2 宽），需要更复杂的逻辑，目前没必要。
     */
    private String truncate(String s, int maxLen) {
        if (s == null) return "";
        if (s.length() <= maxLen) return s;
        return s.substring(0, maxLen) + "...";
    }
}