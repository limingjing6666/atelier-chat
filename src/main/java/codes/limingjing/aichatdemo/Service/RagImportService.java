package codes.limingjing.aichatdemo.Service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * RAG 文档导入服务:解析上传文件 → 切分 → 向量化 → 入库。
 */
public interface RagImportService {

    /**
     * 导入上传文件到向量库。
     * 取当前用户名 → 解析上传文件为 Document → 设置 metadata(userName/fileName/uploadTime)
     * → 用 EmbeddingStoreIngestor(DocumentByLineSplitter(200,50))做切分+向量化+入库
     */
    void importDocs(MultipartFile file) throws IOException;
}
