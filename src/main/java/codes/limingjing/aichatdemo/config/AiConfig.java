package codes.limingjing.aichatdemo.config;


import codes.limingjing.aichatdemo.Common.BaseContext;
import dev.langchain4j.community.model.dashscope.QwenEmbeddingModel;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.chroma.ChromaApiVersion;
import dev.langchain4j.store.embedding.chroma.ChromaEmbeddingStore;
import dev.langchain4j.store.embedding.filter.MetadataFilterBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AiConfig {


    @Bean
    public EmbeddingModel embeddingModel(){
        return QwenEmbeddingModel.builder()
                .apiKey("sk-198fb823515f4ed0add7a31de642fcd7")
                .modelName("text-embedding-v2")
                .build();
    }

    @Bean("knowledgeStore")
    public EmbeddingStore<TextSegment>  knowledgeStore(){
        return ChromaEmbeddingStore.builder()
                .baseUrl("http://localhost:8010")
                .apiVersion(ChromaApiVersion.V2)
                .collectionName("java_doc")
                .logRequests(true)
                .logResponses(true)
                .build();
    }

    @Bean("memoryStore")
    public EmbeddingStore<TextSegment>  memoryStore(){
        return ChromaEmbeddingStore.builder()
                .baseUrl("http://localhost:8010")
                .apiVersion(ChromaApiVersion.V2)
                .collectionName("chat_memory_vectors")
                .logRequests(true)
                .logResponses(true)
                .build();
    }




    @Bean
    public ContentRetriever contentRetriever(
            @Qualifier("knowledgeStore") EmbeddingStore<TextSegment> store,
            EmbeddingModel model
    ){
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(store)
                .embeddingModel(model)
                .dynamicFilter(query -> MetadataFilterBuilder.metadataKey("userName").isEqualTo(BaseContext.getCurrentUserName()))
                .maxResults(3)
                .minScore(0.3)
                .build();
    }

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
    public Executor docProcessingExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(3);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("Doc-Process-");
        executor.initialize();
        return executor;
    }
}
