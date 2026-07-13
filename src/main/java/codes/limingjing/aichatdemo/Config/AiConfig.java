package codes.limingjing.aichatdemo.Config;


import dev.langchain4j.community.model.dashscope.QwenEmbeddingModel;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.chroma.ChromaApiVersion;
import dev.langchain4j.store.embedding.chroma.ChromaEmbeddingStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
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
            @Qualifier("memoryStore") EmbeddingStore<TextSegment> store,
            EmbeddingModel model
    ){

        return EmbeddingStoreContentRetriever.builder()

                .embeddingStore(store)

                .embeddingModel(model)

                .maxResults(3)

                .minScore(0.3)

                .build();

    }
}
