package codes.limingjing.aichatdemo.functioncall;

import codes.limingjing.aichatdemo.pojo.ChatSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * 工具层公共辅助:通过 sessionId 反查当前登录用户名。
 *
 * 为什么需要它:
 *   LangChain4j 的工具方法运行在独立的流式处理线程上,
 *   BaseContext 的 ThreadLocal 在这里取不到,
 *   所以凡是需要鉴权的工具,都必须通过 @ToolMemoryId sessionId -> ChatSession -> userName 链路拿用户。
 *
 * 为什么直接用 MongoTemplate 而不是 ChatSessionService:
 *   原本注入 ChatSessionService 会形成循环依赖:
 *     ChatSessionServiceImpl -> MemoryReflectionService -> MemoryReflectionAssistant
 *     -> MemoryTools -> ToolSessionResolver -> ChatSessionService(回到起点)
 *   getById() 本身只是 mongoTemplate.findOne(),没有任何业务逻辑,
 *   直接用 MongoTemplate 绕过 Service 层即可打破循环,且不引入 @Lazy 补丁。
 */
@Component
public class ToolSessionResolver {

    @Autowired
    private MongoTemplate mongoTemplate;

    /**
     * 通过 sessionId 反查 userName。
     * @return 找不到时返回 null(调用方应给出友好提示)
     */
    public String resolveUserName(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return null;
        ChatSession session = mongoTemplate.findOne(
                Query.query(Criteria.where("_id").is(sessionId)),
                ChatSession.class);
        return session == null ? null : session.getUserName();
    }
}
