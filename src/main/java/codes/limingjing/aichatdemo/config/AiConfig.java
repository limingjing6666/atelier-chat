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
}
