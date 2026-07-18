package codes.limingjing.aichatdemo.pojo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.Date;

/**
 * Agent 工作笔记（agent 在服务该用户时需要记住的事）。
 *
 * 每个用户可以有多条工作笔记，存在 MongoDB 的 chat_memories_memos 集合中。
 * 内容包括：环境配置、工具用法、Agent 自身角色设定、操作约束、教训记录。
 * 总字符上限 2200，超限时按 createTime 自动驱逐最旧条目。
 *
 * 与 UserProfile 的区别：
 *   - UserProfile (user) = 用户是谁（换 AI 依然有用）
 *   - Memo (memory) = Agent 的工作笔记（换 AI 就作废）
 */
@Document(collection = "chat_memories_memos") // 在 Mongo 中建一个名为 chat_memories_memos 的集合
public class Memo {
    @Id
    private String id;

    private String userName;  // 区分是哪个用户的工作笔记

    private String fact;      // 工作笔记条目（比如："Windows 环境只有 python 没有 python3"、"API 返回 429 时需要退避"）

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