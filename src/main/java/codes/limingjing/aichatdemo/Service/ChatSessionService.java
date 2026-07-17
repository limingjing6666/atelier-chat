package codes.limingjing.aichatdemo.Service;

import codes.limingjing.aichatdemo.Pojo.ChatSession;

import java.util.List;

/**
 * 聊天会话管理服务:会话的增删改查、标题生成、活跃度更新。
 */
public interface ChatSessionService {

    /**
     * 创建一个新会话,生成 sessionId 并写入 chat_sessions。
     * sessionId 格式: {@code <username>-<8位UUID去横线>},同时也是 memoryId。
     */
    ChatSession create(String username, String soulId);

    /**
     * 根据 sessionId 查一条会话。不存在返回 null。
     */
    ChatSession getById(String sessionId);

    /**
     * 列出一个用户的所有会话,按 updateTime 倒序(最新的在前)。
     */
    List<ChatSession> listByUser(String username);

    /**
     * 流式对话完成时调用,更新会话的最近活跃时间、消息计数(+2)、最后一条预览(截前 50 字)。
     * 用 $inc 防并发丢更新。
     */
    void touch(String sessionId, String newPreview);

    /**
     * 当用户发出第一条消息时,根据消息内容生成简短标题(去换行 → 截前 30 字)。
     */
    void autoTitleFromFirstMessage(String sessionId, String userMessage);

    /**
     * 用户在侧栏里编辑会话标题时调用。
     */
    void rename(String sessionId, String newTitle);

    /**
     * 删除会话(两步:删 chat_sessions 元数据 + 调 MongoChatMemoryStore.deleteMessages() 删 chat_memories 消息)。
     * @return 是否真的删了一条
     */
    boolean delete(String sessionId);
}
