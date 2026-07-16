package codes.limingjing.aichatdemo.Pojo;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

@Data
@Document(collection = "session_document")
public class SessionDocument {

    @Id
    private String id;
    
    private String sessionId;
    
    private String userName;
    
    private String fileName;
    
    // Markdown 全文。如果由于文件过大被切块，则此处为 null，由向量检索负责。
    private String content;
    
    // 是否为长文（已被切块且存入 ChromaDB）
    private boolean isLargeFile;
    
    private Date createTime;
}
