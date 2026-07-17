package codes.limingjing.aichatdemo.FunctionCall;

import codes.limingjing.aichatdemo.Pojo.ChatSession;
import codes.limingjing.aichatdemo.Service.ChatSessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 工具层公共辅助:通过 sessionId 反查当前登录用户名。
 *
 * 为什么需要它:
 *   LangChain4j 的工具方法运行在独立的流式处理线程上,
 *   BaseContext 的 ThreadLocal 在这里取不到,
 *   所以凡是需要鉴权的工具,都必须通过 @ToolMemoryId sessionId → ChatSession → userName 链路拿用户。
 */
@Component
public class ToolSessionResolver {

    @Autowired
    private ChatSessionService chatSessionService;

    /**
     * 通过 sessionId 反查 userName。
     * @return 找不到时返回 null(调用方应给出友好提示)
     */
    public String resolveUserName(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return null;
        ChatSession session = chatSessionService.getById(sessionId);
        return session == null ? null : session.getUserName();
    }
}
