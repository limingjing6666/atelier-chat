package codes.limingjing.aichatdemo.functioncall;

import codes.limingjing.aichatdemo.pojo.KnowledgeChunk;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.filter.MetadataFilterBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * 知识库检索类工具:用户文档语义检索 + 会话临时文件检索。
 * 采用父子索引架构:子块做语义检索 → parentId 回溯父块 → 返回完整上下文。
 */
@Slf4j
@Component("knowledgeTools")
public class KnowledgeTools {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    @Qualifier("knowledgeStore")
    private EmbeddingStore<TextSegment> knowledgeStore;

    @Autowired
    private ToolSessionResolver sessionResolver;

    @Value("${rag.search.tool-max-results}")
    private int toolMaxResults;
    @Value("${rag.search.min-score}")
    private double minScore;

    // ========== 以下工具已由 UserAwareContentRetriever 替代 ==========
    // 保留代码以备回滚或对比,启用 ContentRetriever 后避免重复检索故注释
    /*
    @Tool("从用户的知识库中检索信息。当用户提出与他上传的文档、资料相关的问题时，调用此工具进行语义检索。")
    public String searchKnowledgeBase(
            @ToolMemoryId String sessionId,
            @P("与问题相关的核心语义查询，用自然语言描述") String query) {

        String username = sessionResolver.resolveUserName(sessionId);
        if (username == null) return "会话已失效,无法检索知识库。";

        try {
            Embedding queryEmbedding = embeddingModel.embed(query).content();

            EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                    .queryEmbedding(queryEmbedding)
                    .maxResults(5)
                    .minScore(0.3)
                    .filter(MetadataFilterBuilder.metadataKey("userName").isEqualTo(username))
                    .build();

            EmbeddingSearchResult<TextSegment> results = knowledgeStore.search(searchRequest);

            if (results.matches().isEmpty()) {
                return "在你的知识库中没有找到与该问题相关的信息。";
            }

            StringBuilder sb = new StringBuilder("从知识库中检索到以下相关内容：\n\n");
            java.util.Set<String> seenParentIds = new java.util.HashSet<>();

            for (var match : results.matches()) {
                TextSegment segment = match.embedded();
                if (segment == null || segment.metadata() == null) continue;

                String parentId = segment.metadata().getString("parentId");
                String fileName = segment.metadata().getString("fileName");

                if (parentId != null && !seenParentIds.contains(parentId)) {
                    seenParentIds.add(parentId);

                    KnowledgeChunk parentChunk = mongoTemplate.findById(parentId, KnowledgeChunk.class);
                    if (parentChunk != null) {
                        sb.append("--- 来源: ").append(fileName != null ? fileName : "未知文件").append(" ---\n");
                        sb.append(parentChunk.getContent()).append("\n\n");
                    }
                }
            }

            return sb.toString();

        } catch (Exception e) {
            log.error("知识库检索失败", e);
            return "知识库检索出错: " + e.getMessage();
        }
    }
    */
    // ========== 以下 searchSessionFiles 保留(会话临时文件检索,ContentRetriever 不覆盖) ==========

    /**
     * 会话临时文件检索工具。
     * 当用户上传了超大文件(长文),且大模型判断需要从此文件中获取信息时调用。
     */
    @Tool("从当前会话用户上传的超大临时文件（长文）中做语义检索，返回匹配的文本片段。" +
          "何时调用：用户在本会话上传了大文件（系统提示中标注为 '[大文件]' 的项），并询问其内容时。" +
          "何时不调用：(1) 用户问的是知识库里上传过的文档（已由 ContentRetriever 自动召回，无需调用）；(2) 用户问通用常识或外部信息；(3) 用户没有上传过大文件时绝对不要调用。" +
          "参数 query：自然语言查询，直接复述用户问题即可，不要提取关键词。" +
          "返回：匹配片段列表（含来源文件名）；无匹配返回 '在当前会话的上传文件中没有找到相关信息'。" +
          "失败处理：若返回无匹配，告知用户文件中可能不含此内容，不要编造答案。")
    public String searchSessionFiles(
            @ToolMemoryId String sessionId,
            @P("与问题相关的语义查询，用自然语言描述") String query) {

        if (sessionId == null || sessionId.isBlank()) {
            return "会话不存在。";
        }

        try {
            Embedding queryEmbedding = embeddingModel.embed(query).content();

            EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                    .queryEmbedding(queryEmbedding)
                    .maxResults(toolMaxResults)
                    .minScore(minScore)
                    .filter(MetadataFilterBuilder.metadataKey("sessionId").isEqualTo(sessionId)
                            .and(MetadataFilterBuilder.metadataKey("type").isEqualTo("session_file")))
                    .build();

            EmbeddingSearchResult<TextSegment> results = knowledgeStore.search(searchRequest);

            if (results.matches().isEmpty()) {
                return "在当前会话的上传文件中没有找到相关信息。";
            }

            StringBuilder sb = new StringBuilder("从上传的大文件中检索到以下相关片段：\n\n");
            for (var match : results.matches()) {
                TextSegment segment = match.embedded();
                if (segment == null || segment.metadata() == null) continue;

                String fileName = segment.metadata().getString("fileName");
                sb.append("--- 来源: ").append(fileName != null ? fileName : "未知文件").append(" ---\n");
                sb.append(segment.text()).append("\n\n");
            }
            return sb.toString();

        } catch (Exception e) {
            log.error("临时文件检索失败", e);
            return "临时文件检索出错: " + e.getMessage();
        }
    }
}
