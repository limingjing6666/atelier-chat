package codes.limingjing.aichatdemo.Pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * 知识库实体。
 * 一个用户可以拥有多个知识库，每个知识库包含多个文档。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "knowledge_bases")
public class KnowledgeBase {

    @Id
    private String id;

    /** 归属用户 */
    private String userName;

    /** 知识库名称 */
    private String name;

    /** 知识库描述 */
    private String description;

    /** 文档数量 */
    private int documentCount;

    private Date createTime;

    private Date updateTime;
}
