package codes.limingjing.aichatdemo.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * 用户绑定的 GitHub Personal Access Token。
 *
 * 每个用户最多一条记录,主键即 userName。
 * token 字段存储的是 AES-GCM 加密后的密文,绝不存明文。
 *
 * 绑定流程:用户在前端粘贴 Fine-grained PAT → 后端加密入库。
 * 使用流程:AI 调用工具时,按当前用户查库 → 解密 → 构建 kohsuke GitHub 客户端。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "github_tokens")
public class GitHubToken {

    /** 用户名,主键,与登录系统 username 一致 */
    @Id
    private String userName;

    /** AES-GCM 加密后的 Token 密文 */
    private String encryptedToken;

    /** 绑定时拉取到的 GitHub 登录名(方便展示) */
    private String githubLogin;

    /** 是否启用(401 时自动置 false,需用户重新绑定) */
    private Boolean enabled;

    /** 绑定时间 */
    private Date createTime;

    /** 最近一次校验时间 */
    private Date lastCheckTime;
}
