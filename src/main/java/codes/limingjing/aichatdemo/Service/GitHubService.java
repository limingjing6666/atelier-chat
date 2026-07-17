package codes.limingjing.aichatdemo.Service;

import codes.limingjing.aichatdemo.Pojo.GitHubToken;
import org.kohsuke.github.GitHub;

import java.io.IOException;

/**
 * GitHub 管理服务:Token 绑定/解绑、客户端构建缓存、仓库/Issue/PR/Star 等操作。
 * 用户需先绑定 Fine-grained PAT,所有方法以当前登录用户身份执行。
 */
public interface GitHubService {

    /** 绑定(或覆盖)用户的 GitHub Token。会立即校验 Token 有效性,成功才入库,并刷新客户端缓存。 */
    GitHubToken bindToken(String userName, String plainToken) throws IOException;

    /** 解绑 */
    void unbindToken(String userName);

    /** 查询绑定状态(不返回明文 Token,抹掉密文避免泄露给前端) */
    GitHubToken getTokenInfo(String userName);

    /**
     * 获取已缓存的客户端,无则从库里解密 Token 构建并缓存。
     * @throws IllegalStateException 用户未绑定或 Token 已禁用
     * @throws IOException Token 失效(401)等网络层错误
     */
    GitHub getClient(String userName) throws IOException;

    /** 获取当前登录用户的 GitHub 资料 */
    String getMyProfile(String userName) throws IOException;

    /** 列出当前用户的仓库 */
    String listMyRepositories(String userName, int limit) throws IOException;

    /** 查看指定仓库详情 */
    String getRepositoryInfo(String userName, String ownerSlashRepo) throws IOException;

    /** 列出仓库 Issue */
    String listIssues(String userName, String ownerSlashRepo, int limit) throws IOException;

    /** 创建 Issue */
    String createIssue(String userName, String ownerSlashRepo, String title, String body) throws IOException;

    /** 给 Issue 添加评论 */
    String commentIssue(String userName, String ownerSlashRepo, int issueNumber, String body) throws IOException;

    /** 列出仓库 PR */
    String listPullRequests(String userName, String ownerSlashRepo, int limit) throws IOException;

    /** 给 PR 添加评论 */
    String commentPullRequest(String userName, String ownerSlashRepo, int prNumber, String body) throws IOException;

    /** 给别人的仓库点 star(幂等) */
    String starRepository(String userName, String ownerSlashRepo) throws IOException;

    /** 查询某用户/组织的基本信息(不限于自己) */
    String getUserInfo(String userName, String targetLogin) throws IOException;

    /** 把 IOException 转成友好提示,供工具层直接返回给 AI(区分 401/403/404 等) */
    String friendlyError(String userName, Exception e);
}
