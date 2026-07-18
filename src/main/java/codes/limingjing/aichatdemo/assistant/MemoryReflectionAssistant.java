package codes.limingjing.aichatdemo.assistant;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.service.spring.AiService;

import static dev.langchain4j.service.spring.AiServiceWiringMode.EXPLICIT;

/**
 * 记忆反思 Agent(方案 C)。
 *
 * 独立的非流式 AiService,用同步模型(OpenAiChatModel)以便反思回合能直接拿到
 * 完整结果并执行 memory 工具。
 *
 * 设计要点:
 *   - 绑定 noopChatMemoryProvider(InMemoryChatMemoryStore + maxMessages=2),
 *     满足 LangChain4j "有 @MemoryId 就必须有 ChatMemoryProvider" 的校验要求,
 *     但用纯内存存储,反思回合的 nudge 指令和 [NO_MEMORY_UPDATE] 回复不会
 *     污染主对话的 MongoChatMemoryStore。
 *   - 反思所需的最近对话由 MemoryReflectionService 手动从 MongoChatMemoryStore 读取
 *     并拼到 @UserMessage 里传入。
 *   - 复用 memoryTools,使反思 Agent 能直接调用 memory 工具写入。
 *   - @MemoryId(sessionId) 用于把 sessionId 传给 memoryTools 的 @ToolMemoryId,
 *     memoryTools 通过它反查 userName 后直接操作 MongoDB 写入记忆。
 *
 * 触发时机:由 MemoryReflectionService 在每 N 轮对话结束后异步调用。
 * 设计参考:Hermes Agent 的 Periodic Nudge 机制。
 */
@AiService(
        wiringMode = EXPLICIT,
        chatModel = "reflectionChatModel",
        chatMemoryProvider = "noopChatMemoryProvider",
        tools = {"memoryTools"}
)
public interface MemoryReflectionAssistant {

    /**
     * 反思回合:让模型审查最近对话,判断是否需要写入 memory。
     *
     * @param sessionId 会话 ID(通过 @MemoryId 注入,LangChain4j 会传给 @ToolMemoryId)
     * @param sys       反思系统提示词(从 memory-reflection.md 加载,通过 @V 注入 @SystemMessage 模板)
     * @param nudge     反思触发指令(包含最近对话窗口)
     * @return 模型回复;若调用了 memory 工具,工具会自动执行
     */
    @SystemMessage("{{sys}}")
    String reflect(@MemoryId String sessionId,
                   @V("sys") String sys,
                   @UserMessage String nudge);
}
