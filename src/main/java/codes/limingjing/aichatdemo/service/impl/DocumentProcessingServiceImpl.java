package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.constant.DocumentStatus;
import codes.limingjing.aichatdemo.pojo.KnowledgeBase;
import codes.limingjing.aichatdemo.pojo.KnowledgeChunk;
import codes.limingjing.aichatdemo.pojo.KnowledgeDocument;
import codes.limingjing.aichatdemo.service.DocumentProcessingService;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档处理服务：负责异步解析上传文件 → 父块切分 → 子块向量化 → 入库。
 *
 * 处理流水线：
 *   1. 解析文件内容为纯文本
 *   2. 递归分块切成父块（~1500 字符，200 字符重叠）
 *   3. 每个父块再切成子块（~300 字符，50 字符重叠）
 *   4. 子块做 Embedding，带 Metadata 存入 ChromaDB
 *   5. 父块原文存入 MongoDB（knowledge_chunks 集合）
 *   6. 更新文档状态为 READY
 */
@Service
@Slf4j
public class DocumentProcessingServiceImpl implements DocumentProcessingService {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    @Qualifier("knowledgeStore")
    private EmbeddingStore<TextSegment> knowledgeStore;

    @Value("${doc-processing.chunk.parent-size}")
    private int parentChunkSize;
    @Value("${doc-processing.chunk.parent-overlap}")
    private int parentChunkOverlap;
    @Value("${doc-processing.chunk.child-size}")
    private int childChunkSize;
    @Value("${doc-processing.chunk.child-overlap}")
    private int childChunkOverlap;

    /**
     * 异步处理上传的文档。
     * 由 Controller 在保存文件后调用，不阻塞用户请求。
     */
    @Override
    @Async("docProcessingExecutor")
    public void processDocument(String documentId, String knowledgeBaseId,
                                String userName, String fileName, InputStream inputStream) {
        log.info("开始处理文档: docId={}, fileName={}", documentId, fileName);

        try {
            // ========== 第一步：解析文件内容 ==========
            String rawText = extractText(fileName, inputStream);

            if (rawText == null || rawText.isBlank()) {
                markFailed(documentId, "文件内容为空或无法解析");
                return;
            }

            // ========== 第二步：切父块 ==========
            Document doc = Document.from(rawText);
            List<TextSegment> parentSegments = DocumentSplitters
                    .recursive(1500, 200)
                    .split(doc);

            int totalChildCount = 0;

            for (int i = 0; i < parentSegments.size(); i++) {
                String parentText = parentSegments.get(i).text();

                // 存父块到 MongoDB
                KnowledgeChunk parentChunk = new KnowledgeChunk();
                parentChunk.setId(documentId + "-p-" + i);
                parentChunk.setDocumentId(documentId);
                parentChunk.setKnowledgeBaseId(knowledgeBaseId);
                parentChunk.setUserName(userName);
                parentChunk.setChunkIndex(i);
                parentChunk.setContent(parentText);
                parentChunk.setCreateTime(new Date());
                mongoTemplate.save(parentChunk);

                // ========== 第三步：父块再切子块 ==========
                Document parentDoc = Document.from(parentText);
                List<TextSegment> childSegments = DocumentSplitters
                        .recursive(childChunkSize, childChunkOverlap)
                        .split(parentDoc);

                // ========== 第四步：子块做 Embedding 存入向量库 ==========
                for (TextSegment child : childSegments) {
                    // 构建带 Metadata 的子块
                    Metadata metadata = new Metadata();
                    metadata.put("userName", userName);
                    metadata.put("kbId", knowledgeBaseId);
                    metadata.put("documentId", documentId);
                    metadata.put("parentId", parentChunk.getId());
                    metadata.put("fileName", fileName);

                    TextSegment enrichedChild = TextSegment.from(child.text(), metadata);
                    Embedding embedding = embeddingModel.embed(enrichedChild).content();
                    knowledgeStore.add(embedding, enrichedChild);

                    totalChildCount++;
                }
            }

            // ========== 第五步：更新文档状态 ==========
            KnowledgeDocument knowledgeDoc = mongoTemplate.findById(documentId, KnowledgeDocument.class);
            if (knowledgeDoc != null) {
                knowledgeDoc.setStatus(DocumentStatus.READY.name());
                knowledgeDoc.setChunkCount(totalChildCount);
                mongoTemplate.save(knowledgeDoc);
            }

            // 更新知识库文档计数
            KnowledgeBase kb = mongoTemplate.findById(knowledgeBaseId, KnowledgeBase.class);
            if (kb != null) {
                kb.setDocumentCount(kb.getDocumentCount() + 1);
                kb.setUpdateTime(new Date());
                mongoTemplate.save(kb);
            }

            log.info("文档处理完成: docId={}, 父块数={}, 子块数={}",
                    documentId, parentSegments.size(), totalChildCount);

        } catch (Exception e) {
            log.error("文档处理失败: docId={}", documentId, e);
            markFailed(documentId, e.getMessage());
        }
    }

    /**
     * 根据文件扩展名提取纯文本。
     * 目前支持：.txt, .md, .java, .py, .json, .xml, .yaml, .yml, .csv
     * 未来可以引入 Apache Tika 支持 PDF/Word。
     */
    @Override
    public String extractText(String fileName, InputStream inputStream) {
        String lowerName = fileName.toLowerCase();

        // 纯文本类文件：直接读取
        if (lowerName.endsWith(".txt") || lowerName.endsWith(".md")
                || lowerName.endsWith(".java") || lowerName.endsWith(".py")
                || lowerName.endsWith(".json") || lowerName.endsWith(".xml")
                || lowerName.endsWith(".yaml") || lowerName.endsWith(".yml")
                || lowerName.endsWith(".csv") || lowerName.endsWith(".log")
                || lowerName.endsWith(".js") || lowerName.endsWith(".ts")
                || lowerName.endsWith(".html") || lowerName.endsWith(".css")
                || lowerName.endsWith(".sql") || lowerName.endsWith(".sh")
                || lowerName.endsWith(".properties") || lowerName.endsWith(".conf")) {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                return reader.lines().collect(Collectors.joining("\n"));
            } catch (Exception e) {
                log.error("读取文本文件失败: {}", fileName, e);
                return null;
            }
        }

        // 不支持的格式或者是二进制格式，交给 Tika 解析
        try {
            org.apache.tika.parser.AutoDetectParser parser = new org.apache.tika.parser.AutoDetectParser();
            org.apache.tika.metadata.Metadata metadata = new org.apache.tika.metadata.Metadata();
            org.apache.tika.parser.ParseContext context = new org.apache.tika.parser.ParseContext();
            codes.limingjing.aichatdemo.util.MarkdownContentHandler handler = new codes.limingjing.aichatdemo.util.MarkdownContentHandler();
            
            parser.parse(inputStream, handler, metadata, context);
            
            String mdText = handler.toString();
            if (!mdText.isBlank()) {
                return mdText;
            }
        } catch (Exception e) {
            log.error("Tika 解析文件失败: {}", fileName, e);
        }

        log.warn("无法提取文本或文件为空: {}", fileName);
        return null;
    }

    /** 标记文档处理失败 */
    private void markFailed(String documentId, String errorMessage) {
        KnowledgeDocument doc = mongoTemplate.findById(documentId, KnowledgeDocument.class);
        if (doc != null) {
            doc.setStatus(DocumentStatus.FAILED.name());
            doc.setErrorMessage(errorMessage);
            mongoTemplate.save(doc);
        }
    }
}
