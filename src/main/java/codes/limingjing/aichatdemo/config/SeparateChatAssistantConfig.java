package codes.limingjing.aichatdemo.config;


import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.store.memory.chat.InMemoryChatMemoryStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

@Configuration
public class SeparateChatAssistantConfig {

    private static final Map<String, Object> GO_PARAMETERS = Map.of("thinking", Map.of("type", "disabled"));

    private final Map<String, String> goHeaders = Map.of(
            "x-opencode-session", "ses_" + UUID.randomUUID().toString().replace("-", ""),
            "User-Agent", "Ai-chat-demo/1.0");

    @Autowired
    MongoChatMemoryStore mongoChatMemoryStore;

    @Bean
    ChatMemoryProvider chatMemoryProvider(
            @Value("${ai.chat-memory-max-messages}") int maxMessages) {
        return memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .chatMemoryStore(mongoChatMemoryStore)
                .maxMessages(maxMessages)
                .build();
    }


    @Bean
    public OpenAiStreamingChatModel openAiStreamingChatModel(
            @Value("${langchain4j.open-ai.chat-model.base-url}") String baseUrl,
            @Value("${langchain4j.open-ai.chat-model.api-key}") String apiKey,
            @Value("${langchain4j.open-ai.chat-model.model-name}") String modelName,
            Environment environment) {
        var builder = OpenAiStreamingChatModel.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .modelName(modelName)
                .accumulateToolCallId(false); // 禁止 ID 累加
        if (environment.matchesProfiles("opencode-go")) {
            builder.customHeaders(goHeaders).customParameters(GO_PARAMETERS);
        }
        return builder.build();
    }

    /**
     * 非流式 ChatModel,用于记忆反思 Agent(方案 C)。
     * 复用主对话的 DeepSeek 配置,只是改为同步调用,便于反思回合拿到完整结果后执行 memory 工具。
     * 设置 timeout 防止 DeepSeek 卡死耗尽反思线程池(问题 4 修复)。
     * Bean 名用 reflectionChatModel 避免与 LangChain4j AutoConfig 的 openAiChatModel 冲突。
     */
    @Bean
    public OpenAiChatModel reflectionChatModel(
            @Value("${langchain4j.open-ai.chat-model.base-url}") String baseUrl,
            @Value("${langchain4j.open-ai.chat-model.api-key}") String apiKey,
            @Value("${langchain4j.open-ai.chat-model.model-name}") String modelName,
            @Value("${langchain4j.open-ai.chat-model.log-requests:false}") boolean logRequests,
            @Value("${langchain4j.open-ai.chat-model.log-responses:false}") boolean logResponses,
            @Value("${ai.memory.reflection.timeout-ms:30000}") long timeoutMs,
            Environment environment) {
        var builder = OpenAiChatModel.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .modelName(modelName)
                // 注意:这两个开关只作用于反思模型(手动 Bean,AutoConfig 不生效)。
                // 诊断"反思不记录"时必须开 true,否则看不到模型实际返回的是
                // tool_call 还是纯文本——这是定位根因的决定性证据。
                .logRequests(logRequests)
                .logResponses(logResponses)
                .timeout(Duration.ofMillis(timeoutMs));
        if (environment.matchesProfiles("opencode-go")) {
            builder.customHeaders(goHeaders).customParameters(GO_PARAMETERS);
        }
        return builder.build();
    }

    /**
     * 反思 Agent 专用 ChatMemoryProvider。
     *
     * 为什么需要它:
     *   LangChain4j 校验要求:有 @MemoryId 就必须配 ChatMemoryProvider。
     *   但反思 Agent 不能用主对话的 chatMemoryProvider(基于 MongoChatMemoryStore),
     *   否则反思回合的 nudge 指令和 [NO_MEMORY_UPDATE] 回复会污染主对话的 chat memory。
     *
     * 解决方案:
     *   用 InMemoryChatMemoryStore(纯内存,不持久化) + maxMessages=2(只存当前这轮反思)。
     *   不污染任何持久化存储(MongoDB)。
     *   @MemoryId(sessionId) 只用于把 sessionId 传给 memoryTools 的 @ToolMemoryId,
     *   实际的 memory 写入由 memoryTools 直接操作 MongoDB,与这个 memory provider 无关。
     *
     * 已知的轻微内存泄漏(可接受):
     *   InMemoryChatMemoryStore 内部是 ConcurrentHashMap,每个 sessionId 会留下一个条目
     *   (约 2 条消息,几百字节),永远不会被主动删除,只有应用重启才清空。
     *   对本项目(单用户 demo)影响可忽略;若后续多用户上线,可改为在 MemoryReflectionService
     *   的 doReflection 结束后主动清空该 sessionId 的内存条目。
     */
    @Bean
    public ChatMemoryProvider noopChatMemoryProvider() {
        InMemoryChatMemoryStore inMemoryStore = new InMemoryChatMemoryStore();
        return memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .chatMemoryStore(inMemoryStore)
                .maxMessages(2)
                .build();
    }


}
