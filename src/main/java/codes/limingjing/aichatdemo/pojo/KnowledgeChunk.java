package codes.limingjing.aichatdemo.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * 知识库父块实体（Parent Chunk）。
 *
 * 父子索引架构：
 *   - 父块（本类）存在 MongoDB 中，保存完整的大段文本（~1500 字符），用于给大模型提供充分上下文。
 *   - 子块存在向量库（ChromaDB）中，保存精炼的小段文本（~300 字符），用于高精度语义检索。
 *   - 子块的 Metadata 中包含 parentId，指向本表的 _id，实现"检索子块 → 回溯父块"。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "knowledge_chunks")
public class KnowledgeChunk {

    @Id
    private String id;

    /** 所属文档 ID */
    private String documentId;

    /** 所属知识库 ID */
    private String knowledgeBaseId;

    /** 归属用户 */
    private String userName;

    /** 在文档中的顺序（从 0 开始） */
    private int chunkIndex;

    /** 所在章节标题（如果能解析到） */
    private String sectionTitle;

    /** 父块原文内容 */
    private String content;

    private Date createTime;
}
