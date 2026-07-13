package codes.limingjing.aichatdemo.Pojo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.Date;

@Document(collection = "chat_memories_memos") // 在 Mongo 中建一个名为 chat_memories_memos 的集合
public class Memo {
    @Id
    private String id;

    private String userName;  // 区分是哪个用户的记忆

    private String fact;      // 记住的具体事情（比如："我的老婆叫小美"、"我平时喜欢用Python"）

    private Date createTime;  // 记住的时间
    // 下面是 Getter 和 Setter
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getFact() { return fact; }
    public void setFact(String fact) { this.fact = fact; }
    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}