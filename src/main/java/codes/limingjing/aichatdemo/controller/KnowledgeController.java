package codes.limingjing.aichatdemo.controller;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.constant.DocumentStatus;
import codes.limingjing.aichatdemo.pojo.KnowledgeBase;
import codes.limingjing.aichatdemo.pojo.KnowledgeDocument;
import codes.limingjing.aichatdemo.service.DocumentProcessingService;
import codes.limingjing.aichatdemo.service.KnowledgeBaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * 知识库管理控制器。
 * 提供知识库 CRUD 和文档上传/管理功能。
 */
@RestController
@RequestMapping("/v1/api/kb")
@Slf4j
public class KnowledgeController {

    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @Autowired
    private DocumentProcessingService documentProcessingService;

    @Autowired
    private MongoTemplate mongoTemplate;

    // ================= 知识库 CRUD =================

    /**
     * 创建知识库
     */
    @PostMapping
    public ResponseEntity<KnowledgeBase> createKnowledgeBase(
            @RequestParam("name") String name,
            @RequestParam(value = "description", required = false, defaultValue = "") String description) {

        String userName = BaseContext.getCurrentUserName();
        KnowledgeBase kb = knowledgeBaseService.create(userName, name, description);
        return ResponseEntity.ok(kb);
    }

    /**
     * 列出当前用户的所有知识库
     */
    @GetMapping
    public ResponseEntity<List<KnowledgeBase>> listKnowledgeBases() {
        String userName = BaseContext.getCurrentUserName();
        return ResponseEntity.ok(knowledgeBaseService.listByUser(userName));
    }

    /**
     * 删除知识库（级联删除文档、分块、向量）
     */
    @DeleteMapping("/{kbId}")
    public ResponseEntity<Map<String, String>> deleteKnowledgeBase(@PathVariable String kbId) {
        String userName = BaseContext.getCurrentUserName();
        knowledgeBaseService.delete(kbId, userName);
        return ResponseEntity.ok(Map.of("message", "知识库已删除"));
    }

    // ================= 文档管理 =================

    /**
     * 上传文档到知识库。
     * 文件会被异步处理（解析 → 分块 → 向量化）。
     */
    @PostMapping("/{kbId}/documents")
    public ResponseEntity<KnowledgeDocument> uploadDocument(
            @PathVariable String kbId,
            @RequestParam("file") MultipartFile file) {

        String userName = BaseContext.getCurrentUserName();

        // 归属校验
        knowledgeBaseService.getById(kbId, userName);

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        // 创建文档记录（status=PROCESSING）
        KnowledgeDocument doc = new KnowledgeDocument();
        doc.setId(kbId + "-doc-" + UUID.randomUUID().toString().substring(0, 6));
        doc.setKnowledgeBaseId(kbId);
        doc.setUserName(userName);
        doc.setFileName(file.getOriginalFilename());
        doc.setFileSize(file.getSize());
        doc.setStatus("PROCESSING");
        doc.setChunkCount(0);
        doc.setCreateTime(new Date());
        mongoTemplate.save(doc);

        // 启动异步处理流水线
        try {
            documentProcessingService.processDocument(
                    doc.getId(), kbId, userName,
                    file.getOriginalFilename(), file.getInputStream()
            );
        } catch (Exception e) {
            log.error("启动文档处理失败", e);
            doc.setStatus(DocumentStatus.FAILED.name());
            doc.setErrorMessage("无法读取文件: " + e.getMessage());
            mongoTemplate.save(doc);
        }

        return ResponseEntity.ok(doc);
    }

    /**
     * 列出某知识库下的所有文档
     */
    @GetMapping("/{kbId}/documents")
    public ResponseEntity<List<KnowledgeDocument>> listDocuments(@PathVariable String kbId) {
        String userName = BaseContext.getCurrentUserName();
        return ResponseEntity.ok(knowledgeBaseService.listDocuments(kbId, userName));
    }

    /**
     * 删除单个文档
     */
    @DeleteMapping("/{kbId}/documents/{docId}")
    public ResponseEntity<Map<String, String>> deleteDocument(
            @PathVariable String kbId, @PathVariable String docId) {

        String userName = BaseContext.getCurrentUserName();
        knowledgeBaseService.deleteDocument(kbId, docId, userName);
        return ResponseEntity.ok(Map.of("message", "文档已删除"));
    }
}
