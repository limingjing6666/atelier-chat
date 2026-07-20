package codes.limingjing.aichatdemo.config;


import dev.langchain4j.community.model.dashscope.QwenEmbeddingModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AiConfig {


    @Bean
    public EmbeddingModel embeddingModel(
            @Value("${dashscope.embedding.api-key}") String apiKey,
            @Value("${dashscope.embedding.model-name}") String modelName
    ){
        return QwenEmbeddingModel.builder()
                .apiKey(apiKey)
                .modelName(modelName)
                .build();
    }

//    @Bean("knowledgeStore")
//    public EmbeddingStore<TextSegment>  knowledgeStore(){
//        return ChromaEmbeddingStore.builder()
//                .baseUrl("http://localhost:8010")
//                .apiVersion(ChromaApiVersion.V2)
//                .collectionName("knowledge_vectors")
//                .logRequests(true)
//                .logResponses(true)
//                .build();
//    }
//
//    @Bean("memoryStore")
//    public EmbeddingStore<TextSegment>  memoryStore(){
//        return ChromaEmbeddingStore.builder()
//                .baseUrl("http://localhost:8010")
//                .apiVersion(ChromaApiVersion.V2)
//                .collectionName("chat_memory_vectors")
//                .logRequests(true)
//                .logResponses(true)
//                .build();
//    }




//    @Bean(name = "aiProfileExecutor")
//    public Executor aiProfileExecutor() {
//        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
//        executor.setCorePoolSize(10); // 核心线程数，保证能同时处理 10 个总结任务
//        executor.setMaxPoolSize(50);  // 最大线程数，高峰期可以扩容
//        executor.setQueueCapacity(100); // 队列容量
//        executor.setThreadNamePrefix("AI-Profile-");
//        executor.initialize();
//        return executor;
//    }
    @Bean(name = "docProcessingExecutor")
    public Executor docProcessingExecutor(
            @Value("${doc-processing.executor.core-pool-size}") int corePoolSize,
            @Value("${doc-processing.executor.max-pool-size}") int maxPoolSize,
            @Value("${doc-processing.executor.queue-capacity}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("Doc-Process-");
        executor.initialize();
        return executor;
    }

    /**
     * 记忆反思专用线程池(问题 5 修复)。
     *
     * 与 docProcessingExecutor 隔离,避免:
     *   - 文档向量化(CPU 密集型长任务)占满线程池时,反思任务被阻塞
     *   - 反思任务(IO 等待型,30s timeout)占满线程池时,文档处理被阻塞
     *
     * 反思任务特征:
     *   - 触发频率低(每 3 轮一次,单 session 串行)
     *   - 单次执行时间中等(DeepSeek 非流式调用,通常 2-10s)
     *   - 失败可容忍(静默降级)
     *
     * 参数选择:
     *   - core=2:常态并发 2 个反思任务足够(多用户同时触发)
     *   - max=5:高峰期扩容上限
     *   - queue=20:短队列,超出直接拒绝(反思是 best-effort)
     *   - 拒绝策略:AbortPolicy,抛 RejectedExecutionException,让 ReflectionExecutor
     *     显式捕获并清理 inFlightReflections 标记(P0 bug 修复)
     *     注意:不能用 DiscardPolicy,会静默丢弃任务导致 inFlightReflections 永不清除,
     *     使该 session 的反思永久阻塞
     */
    @Bean(name = "memoryReflectionExecutor")
    public Executor memoryReflectionExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(5);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("Memory-Reflect-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
