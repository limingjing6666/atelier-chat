package codes.limingjing.aichatdemo.Service.impl;

import codes.limingjing.aichatdemo.Pojo.KnowledgeBase;
import codes.limingjing.aichatdemo.Pojo.KnowledgeChunk;
import codes.limingjing.aichatdemo.Pojo.KnowledgeDocument;
import codes.limingjing.aichatdemo.Service.KnowledgeBaseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
public class KnowledgeBaseServiceImpl implements KnowledgeBaseService {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Override
    public KnowledgeBase create(String userName, String name, String description) {
        KnowledgeBase kb = new KnowledgeBase();
        kb.setId(userName + "-kb-" + UUID.randomUUID().toString().substring(0, 6));
        kb.setUserName(userName);
        kb.setName(name);
        kb.setDescription(description);
        kb.setDocumentCount(0);
        kb.setCreateTime(new Date());
        kb.setUpdateTime(new Date());
        mongoTemplate.save(kb);
        log.info("知识库已创建: id={}, name={}, user={}", kb.getId(), name, userName);
        return kb;
    }

    @Override
    public List<KnowledgeBase> listByUser(String userName) {
        return mongoTemplate.find(
                new Query(Criteria.where("userName").is(userName)),
                KnowledgeBase.class
        );
    }

    @Override
    public KnowledgeBase getById(String kbId, String userName) {
        KnowledgeBase kb = mongoTemplate.findById(kbId, KnowledgeBase.class);
        if (kb == null) {
            throw new IllegalArgumentException("知识库不存在: " + kbId);
        }
        if (!kb.getUserName().equals(userName)) {
            throw new IllegalAccessError("无权访问此知识库");
        }
        return kb;
    }

    @Override
    public void delete(String kbId, String userName) {
        // 归属校验
        getById(kbId, userName);

        // 1. 删除所有子块向量（通过文档 ID 找到所有父块，向量库中按 kbId 过滤删除）
        // 注意：ChromaDB 的 LangChain4j 客户端目前不支持按 metadata 批量删除，
        // 所以我们标记文档为 DELETED，向量在检索时通过 metadata 过滤自动跳过。
        // 未来可以用 ChromaDB 原生 API 做真删除。

        // 2. 删除所有父块
        mongoTemplate.remove(
                new Query(Criteria.where("knowledgeBaseId").is(kbId)),
                KnowledgeChunk.class
        );

        // 3. 删除所有文档记录
        mongoTemplate.remove(
                new Query(Criteria.where("knowledgeBaseId").is(kbId)),
                KnowledgeDocument.class
        );

        // 4. 删除知识库本身
        mongoTemplate.remove(
                new Query(Criteria.where("_id").is(kbId)),
                KnowledgeBase.class
        );

        log.info("知识库已删除（含级联）: kbId={}", kbId);
    }

    @Override
    public List<KnowledgeDocument> listDocuments(String kbId, String userName) {
        // 归属校验
        getById(kbId, userName);
        return mongoTemplate.find(
                new Query(Criteria.where("knowledgeBaseId").is(kbId)),
                KnowledgeDocument.class
        );
    }

    @Override
    public void deleteDocument(String kbId, String docId, String userName) {
        // 归属校验
        getById(kbId, userName);

        // 删除父块
        mongoTemplate.remove(
                new Query(Criteria.where("documentId").is(docId)),
                KnowledgeChunk.class
        );

        // 删除文档记录
        mongoTemplate.remove(
                new Query(Criteria.where("_id").is(docId)),
                KnowledgeDocument.class
        );

        // 更新知识库文档计数
        KnowledgeBase kb = mongoTemplate.findById(kbId, KnowledgeBase.class);
        if (kb != null) {
            kb.setDocumentCount(Math.max(0, kb.getDocumentCount() - 1));
            kb.setUpdateTime(new Date());
            mongoTemplate.save(kb);
        }

        log.info("文档已删除: docId={}, kbId={}", docId, kbId);
    }
}
