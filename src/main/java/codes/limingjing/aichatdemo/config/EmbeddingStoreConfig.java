package codes.limingjing.aichatdemo.config;


import codes.limingjing.aichatdemo.properties.ChromaProperties;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.chroma.ChromaApiVersion;
import dev.langchain4j.store.embedding.chroma.ChromaEmbeddingStore;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class EmbeddingStoreConfig {

    private final ChromaProperties chromaProperties;

    @Bean("knowledgeStore")
    public EmbeddingStore<TextSegment> knowledgeStore() {
        return buildChroma(chromaProperties.getCollections().getKnowledge());
    }

    @Bean("memoryStore")
    public EmbeddingStore<TextSegment> memoryStore() {
        return buildChroma(chromaProperties.getCollections().getMemory());
    }

    private EmbeddingStore<TextSegment> buildChroma(String collectionName) {
        return ChromaEmbeddingStore.builder()
                .baseUrl(chromaProperties.getBaseUrl())
                .apiVersion(ChromaApiVersion.valueOf(chromaProperties.getApiVersion()))
                .collectionName(collectionName)
                .logRequests(chromaProperties.isLogRequests())
                .logResponses(chromaProperties.isLogResponses())
                .build();
    }

}
