package codes.limingjing.aichatdemo.functioncall;

import codes.limingjing.aichatdemo.pojo.KnowledgeChunk;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.filter.MetadataFilterBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 用户感知的知识库 ContentRetriever。
 *
 * 设计要点:
 *   1. 不依赖 ThreadLocal(LangChain4j 流式线程取不到)
 *   2. 从 Query.metadata().chatMemoryId() 拿 sessionId → 反查 userName
 *   3. 复用父子索引架构:子块检索 → parentId 回溯 MongoDB 父块
 *   4. 与 KnowledgeTools.searchKnowledgeBase 逻辑同源,保证上下文质量一致
 */
@Slf4j
@Component("userAwareContentRetriever")
@RequiredArgsConstructor
public class UserAwareContentRetriever implements ContentRetriever {

    @Qualifier("knowledgeStore")
    private final EmbeddingStore<TextSegment> knowledgeStore;
    private final EmbeddingModel embeddingModel;
    private final MongoTemplate mongoTemplate;
    private final ToolSessionResolver sessionResolver;

    @Value("${rag.search.max-results}")
    private int maxResults;
    @Value("${rag.search.min-score}")
    private double minScore;

    @Override
    public List<Content> retrieve(Query query) {
        // 1. 从 LangChain4j 的 Query 拿 chatMemoryId(即 @MemoryId sessionId)
        Object memoryId = query.metadata().chatMemoryId();
        if (memoryId == null) {
            log.warn("ContentRetriever 拿不到 chatMemoryId,跳过检索");
            return Collections.emptyList();
        }
        String sessionId = memoryId.toString();

        // 2. sessionId → userName(复用 ToolSessionResolver)
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) {
            log.warn("sessionId={} 已失效,跳过检索", sessionId);
            return Collections.emptyList();
        }

        try {
            // 3. 用户问题向量化
            Embedding queryEmbedding = embeddingModel.embed(query.text()).content();

            // 4. 子块检索:按 userName 过滤(多用户隔离)
            EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                    .queryEmbedding(queryEmbedding)
                    .maxResults(maxResults)
                    .minScore(minScore)
                    .filter(MetadataFilterBuilder.metadataKey("userName").isEqualTo(userName))
                    .build();

            EmbeddingSearchResult<TextSegment> results = knowledgeStore.search(searchRequest);
            if (results.matches().isEmpty()) {
                log.info("知识库无召回:userName={}, query={}",
                        userName, query.text().length() > 50 ? query.text().substring(0, 50) : query.text());
                return Collections.emptyList();
            }

            // 5. 父子索引回溯:parentId 去重 → MongoDB 捞父块
            Set<String> seenParentIds = new HashSet<>();
            List<Content> finalContents = new ArrayList<>();
            for (var match : results.matches()) {
                TextSegment segment = match.embedded();
                if (segment == null || segment.metadata() == null) continue;
                String parentId = segment.metadata().getString("parentId");
                if (parentId == null || !seenParentIds.add(parentId)) continue;
                KnowledgeChunk parentChunk = mongoTemplate.findById(parentId, KnowledgeChunk.class);
                if (parentChunk != null && parentChunk.getContent() != null) {
                    finalContents.add(Content.from(parentChunk.getContent()));
                }
            }

            log.info("ContentRetriever 召回:sessionId={}, userName={}, hits={}, parents={}",
                    sessionId, userName, results.matches().size(), finalContents.size());
            return finalContents;

        } catch (Exception e) {
            log.error("ContentRetriever 检索异常:sessionId={}", sessionId, e);
            return Collections.emptyList();
        }
    }
}
