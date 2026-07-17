package codes.limingjing.aichatdemo.Service;

import java.io.InputStream;

/**
 * 文档处理服务:文本提取 + 父子块切分 + 向量化入库。
 */
public interface DocumentProcessingService {

    /**
     * 异步处理上传的文档。由 Controller 在保存文件后调用,不阻塞用户请求。
     * 流水线:解析文本 → 父块切分(~1500/200) → 子块切分(~300/50)
     *        → 子块 Embedding 入 ChromaDB → 父块入 MongoDB → 更新文档状态为 READY
     */
    void processDocument(String documentId, String knowledgeBaseId, String userName, String fileName, InputStream inputStream);

    /**
     * 根据文件扩展名提取纯文本。
     * 支持 .txt/.md/.java/.py/.json/.xml/.yaml/.yml/.csv 等纯文本;
     * 其他格式交由 Apache Tika 解析(PDF/Word 等)。
     */
    String extractText(String fileName, InputStream inputStream);
}
