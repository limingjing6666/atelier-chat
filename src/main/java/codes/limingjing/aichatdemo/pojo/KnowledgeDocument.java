package codes.limingjing.aichatdemo.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * 知识库文档实体。
 * 代表用户上传到某个知识库中的一个文件（PDF/Word/TXT/MD 等）。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "knowledge_documents")
public class KnowledgeDocument {

    @Id
    private String id;

    /** 所属知识库 ID */
    private String knowledgeBaseId;

    /** 归属用户 */
    private String userName;

    /** 原始文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private long fileSize;

    /**
     * 处理状态：
     *   PROCESSING — 正在解析分块
     *   READY      — 处理完成，可被检索
     *   FAILED     — 处理失败
     */
    private String status;

    /** 分块数量 */
    private int chunkCount;

    /** 失败原因（仅 status=FAILED 时有值） */
    private String errorMessage;

    private Date createTime;
}
