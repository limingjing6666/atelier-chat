package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.pojo.SessionDocument;
import codes.limingjing.aichatdemo.service.DocumentProcessingService;
import codes.limingjing.aichatdemo.service.SessionDocumentService;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class SessionDocumentServiceImpl implements SessionDocumentService {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private DocumentProcessingService documentProcessingService;

    @Autowired
    @Qualifier("knowledgeStore") // 可以复用 knowledgeStore，因为都是向量化存储
    private EmbeddingStore<TextSegment> embeddingStore;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Value("${doc-processing.chunk.session-size}")
    private int sessionChunkSize;
    @Value("${doc-processing.chunk.session-overlap}")
    private int sessionChunkOverlap;
    @Value("${doc-processing.chunk.large-file-threshold}")
    private int largeFileThreshold;

    @Override
    public SessionDocument processAndSave(String sessionId, String userName, MultipartFile file) throws Exception {
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null) {
            originalFilename = "unknown";
        }

        // 1. 提取全文
        String rawText = documentProcessingService.extractText(originalFilename, file.getInputStream());
        if (rawText == null || rawText.isBlank()) {
            throw new IllegalArgumentException("无法提取文件文本内容或文件为空");
        }

        SessionDocument doc = new SessionDocument();
        doc.setId(sessionId + "-file-" + UUID.randomUUID().toString().substring(0, 6));
        doc.setSessionId(sessionId);
        doc.setUserName(userName);
        doc.setFileName(originalFilename);
        doc.setCreateTime(new Date());

        // 2. 长短文分级处理
        if (rawText.length() < largeFileThreshold) {
            // 短文：直接存储，后续直接拼接在 Prompt 中
            doc.setContent(rawText);
            doc.setLargeFile(false);
            log.info("处理为短文件直接注入，大小: {}", rawText.length());
        } else {
            // 长文：执行 Chunking 切块
            doc.setContent(null); // 长文不在 Mongo 存全文
            doc.setLargeFile(true);
            
            Document document = Document.from(rawText);
            // 简单切分即可，对于会话文件我们不用像全局知识库那样父子块分离，直接切 500 即可
            List<TextSegment> segments = DocumentSplitters.recursive(sessionChunkSize, sessionChunkOverlap).split(document);
            
            log.info("处理为长文件，进行 Chunking，共 {} 块", segments.size());
            
            for (TextSegment segment : segments) {
                dev.langchain4j.data.document.Metadata metadata = new dev.langchain4j.data.document.Metadata();
                metadata.put("sessionId", sessionId);
                metadata.put("userName", userName);
                metadata.put("fileName", originalFilename);
                metadata.put("type", "session_file");
                
                TextSegment enrichedSegment = TextSegment.from(segment.text(), metadata);
                embeddingStore.add(embeddingModel.embed(enrichedSegment).content(), enrichedSegment);
            }
        }

        mongoTemplate.save(doc);
        return doc;
    }

    @Override
    public List<SessionDocument> getDocumentsBySessionId(String sessionId, String userName) {
        Query query = new Query(Criteria.where("sessionId").is(sessionId).and("userName").is(userName));
        return mongoTemplate.find(query, SessionDocument.class);
    }
}
