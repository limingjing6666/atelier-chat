package codes.limingjing.aichatdemo.Service;

import codes.limingjing.aichatdemo.Pojo.KnowledgeBase;
import codes.limingjing.aichatdemo.Pojo.KnowledgeDocument;

import java.util.List;

/**
 * 知识库管理服务接口。
 */
public interface KnowledgeBaseService {

    /** 创建知识库 */
    KnowledgeBase create(String userName, String name, String description);

    /** 列出用户的所有知识库 */
    List<KnowledgeBase> listByUser(String userName);

    /** 根据 ID 获取知识库（含归属校验） */
    KnowledgeBase getById(String kbId, String userName);

    /** 删除知识库（级联删除文档、父块、向量） */
    void delete(String kbId, String userName);

    /** 列出某知识库下的所有文档 */
    List<KnowledgeDocument> listDocuments(String kbId, String userName);

    /** 删除单个文档（级联删除父块、向量） */
    void deleteDocument(String kbId, String docId, String userName);
}
