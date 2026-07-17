package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.pojo.GitHubToken;
import codes.limingjing.aichatdemo.service.GitHubService;
import codes.limingjing.aichatdemo.util.AesCryptoUtil;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.kohsuke.github.GHIssue;
import org.kohsuke.github.GHIssueComment;
import org.kohsuke.github.GHMyself;
import org.kohsuke.github.GHRepository;
import org.kohsuke.github.GHUser;
import org.kohsuke.github.GitHub;
import org.kohsuke.github.GitHubBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GitHub 能力服务。
 *
 * 职责:
 *   1. 用户 Token 的加密入库 / 解密读取
 *   2. 按 userName 缓存 kohsuke GitHub 客户端(避免每次工具调用重建)
 *   3. 暴露给工具层的能力方法:用户信息、仓库、Issue、PR、Star
 *
 * 客户端缓存失效策略:Token 401 或重新绑定后清掉对应用户的缓存。
 */
@Slf4j
@Service
public class GitHubServiceImpl implements GitHubService {

    private final MongoTemplate mongoTemplate;
    private final org.springframework.web.client.RestTemplate restTemplate;

    @Value("${github.master-key}")
    private String masterKey;

    private AesCryptoUtil aesCryptoUtil;

    /** userName → GitHub 客户端缓存 */
    private final ConcurrentHashMap<String, GitHub> clientCache = new ConcurrentHashMap<>();

    public GitHubServiceImpl(MongoTemplate mongoTemplate,
                         org.springframework.web.client.RestTemplate restTemplate) {
        this.mongoTemplate = mongoTemplate;
        this.restTemplate = restTemplate;
    }

    @PostConstruct
    public void init() {
        this.aesCryptoUtil = new AesCryptoUtil(masterKey);
    }

    // ==================== Token 管理 ====================

    /**
     * 绑定(或覆盖)用户的 GitHub Token。
     * 会立即校验 Token 有效性,成功才入库。
     */
    @Override
    public GitHubToken bindToken(String userName, String plainToken) throws IOException {
        // 先校验 Token 是否有效
        GitHub github = new GitHubBuilder().withOAuthToken(plainToken).build();
        GHMyself myself = github.getMyself();
        String login = myself.getLogin();

        GitHubToken token = mongoTemplate.findById(userName, GitHubToken.class);
        if (token == null) {
            token = new GitHubToken();
            token.setUserName(userName);
            token.setCreateTime(new Date());
        }
        token.setEncryptedToken(aesCryptoUtil.encrypt(plainToken));
        token.setGithubLogin(login);
        token.setEnabled(true);
        token.setLastCheckTime(new Date());
        mongoTemplate.save(token);

        // 刷新客户端缓存
        clientCache.put(userName, github);
        log.info("用户 {} 绑定 GitHub Token 成功,githubLogin={}", userName, login);
        return token;
    }

    /** 解绑 */
    @Override
    public void unbindToken(String userName) {
        mongoTemplate.remove(new Query(Criteria.where("_id").is(userName)), GitHubToken.class);
        clientCache.remove(userName);
    }

    /** 查询绑定状态(不返回明文 Token) */
    @Override
    public GitHubToken getTokenInfo(String userName) {
        GitHubToken token = mongoTemplate.findById(userName, GitHubToken.class);
        if (token != null) {
            token.setEncryptedToken(null); // 抹掉密文,避免泄露给前端
        }
        return token;
    }

    /**
     * 获取已缓存的客户端,无则从库里解密 Token 构建并缓存。
     * @throws IllegalStateException 用户未绑定或 Token 已禁用
     * @throws IOException           Token 失效(401)等网络层错误
     */
    @Override
    public GitHub getClient(String userName) throws IOException {
        GitHub cached = clientCache.get(userName);
        if (cached != null) {
            try {
                // 廉价探活,失败则重建
                cached.getMyself();
                return cached;
            } catch (IOException e) {
                clientCache.remove(userName);
                markDisabledIfNeeded(userName);
            }
        }

        GitHubToken token = mongoTemplate.findById(userName, GitHubToken.class);
        if (token == null) {
            throw new IllegalStateException("尚未绑定 GitHub Token,请先在设置页绑定");
        }
        if (Boolean.FALSE.equals(token.getEnabled())) {
            throw new IllegalStateException("GitHub Token 已失效,请重新绑定");
        }
        String plain = aesCryptoUtil.decrypt(token.getEncryptedToken());
        GitHub github = new GitHubBuilder().withOAuthToken(plain).build();
        clientCache.put(userName, github);
        return github;
    }

    private void markDisabledIfNeeded(String userName) {
        GitHubToken token = mongoTemplate.findById(userName, GitHubToken.class);
        if (token != null && !Boolean.FALSE.equals(token.getEnabled())) {
            token.setEnabled(false);
            mongoTemplate.save(token);
        }
    }

    // ==================== 能力方法(供 GithubTools / Controller 共用) ====================

    /** 获取当前登录用户的 GitHub 资料 */
    @Override
    public String getMyProfile(String userName) throws IOException {
        GitHub github = getClient(userName);
        GHMyself myself = github.getMyself();
        StringBuilder sb = new StringBuilder();
        sb.append("GitHub 用户名: ").append(myself.getLogin()).append("\n");
        sb.append("昵称: ").append(safe(myself.getName())).append("\n");
        sb.append("Bio: ").append(safe(myself.getBio())).append("\n");
        sb.append("公司: ").append(safe(myself.getCompany())).append("\n");
        sb.append("位置: ").append(safe(myself.getLocation())).append("\n");
        sb.append("博客: ").append(safe(myself.getBlog())).append("\n");
        sb.append("公开仓库数: ").append(myself.getPublicRepoCount()).append("\n");
        sb.append("关注者: ").append(myself.getFollowersCount()).append("\n");
        sb.append("正在关注: ").append(myself.getFollowingCount()).append("\n");
        return sb.toString();
    }

    /** 列出当前用户的仓库 */
    @Override
    public String listMyRepositories(String userName, int limit) throws IOException {
        GitHub github = getClient(userName);
        GHMyself myself = github.getMyself();
        Map<String, GHRepository> repos = myself.getRepositories();
        if (repos.isEmpty()) return "你还没有任何 GitHub 仓库。";

        StringBuilder sb = new StringBuilder("你的 GitHub 仓库列表:\n");
        int count = 0;
        for (GHRepository repo : repos.values()) {
            if (count >= limit) break;
            sb.append("- ").append(repo.getFullName());
            sb.append(" [").append(repo.isPrivate() ? "私有" : "公开").append("]");
            sb.append(" ⭐").append(repo.getStargazersCount());
            sb.append(" 🍴").append(repo.getForksCount());
            sb.append("\n  描述: ").append(safe(repo.getDescription())).append("\n");
            sb.append("  默认分支: ").append(safe(repo.getDefaultBranch())).append("\n");
            count++;
        }
        return sb.toString();
    }

    /** 查看指定仓库详情 */
    @Override
    public String getRepositoryInfo(String userName, String ownerSlashRepo) throws IOException {
        GitHub github = getClient(userName);
        GHRepository repo = github.getRepository(ownerSlashRepo);
        StringBuilder sb = new StringBuilder();
        sb.append("仓库: ").append(repo.getFullName()).append("\n");
        sb.append("描述: ").append(safe(repo.getDescription())).append("\n");
        sb.append("可见性: ").append(repo.isPrivate() ? "私有" : "公开").append("\n");
        sb.append("默认分支: ").append(safe(repo.getDefaultBranch())).append("\n");
        sb.append("Stars: ").append(repo.getStargazersCount()).append("\n");
        sb.append("Forks: ").append(repo.getForksCount()).append("\n");
        sb.append("Watchers: ").append(repo.getWatchersCount()).append("\n");
        sb.append("Open Issues: ").append(repo.getOpenIssueCount()).append("\n");
        sb.append("语言: ").append(safe(repo.getLanguage())).append("\n");
        sb.append("主页: ").append(safe(repo.getHtmlUrl().toString())).append("\n");
        return sb.toString();
    }

    /** 列出仓库 Issue */
    @Override
    public String listIssues(String userName, String ownerSlashRepo, int limit) throws IOException {
        GitHub github = getClient(userName);
        GHRepository repo = github.getRepository(ownerSlashRepo);
        List<GHIssue> issues = repo.getIssues(GHIssueStateAdapter.open());
        if (issues.isEmpty()) return "仓库 " + ownerSlashRepo + " 没有打开的 Issue。";
        StringBuilder sb = new StringBuilder("仓库 " + ownerSlashRepo + " 的 Open Issue:\n");
        int count = 0;
        for (GHIssue issue : issues) {
            if (count >= limit) break;
            sb.append("- #").append(issue.getNumber()).append(" ").append(issue.getTitle());
            sb.append(" (by ").append(issue.getUser().getLogin()).append(")\n");
            count++;
        }
        return sb.toString();
    }

    /** 创建 Issue */
    @Override
    public String createIssue(String userName, String ownerSlashRepo, String title, String body) throws IOException {
        GitHub github = getClient(userName);
        GHRepository repo = github.getRepository(ownerSlashRepo);
        GHIssue issue = repo.createIssue(title).body(body).create();
        return "Issue 创建成功: #" + issue.getNumber() + " " + issue.getTitle()
                + "\n链接: " + issue.getHtmlUrl();
    }

    /** 给 Issue 添加评论 */
    @Override
    public String commentIssue(String userName, String ownerSlashRepo, int issueNumber, String body) throws IOException {
        GitHub github = getClient(userName);
        GHRepository repo = github.getRepository(ownerSlashRepo);
        GHIssue issue = repo.getIssue(issueNumber);
        GHIssueComment comment = issue.comment(body);
        return "评论成功,Issue #" + issueNumber + "\n评论链接: " + comment.getHtmlUrl();
    }

    /** 列出仓库 PR */
    @Override
    public String listPullRequests(String userName, String ownerSlashRepo, int limit) throws IOException {
        GitHub github = getClient(userName);
        GHRepository repo = github.getRepository(ownerSlashRepo);
        List<org.kohsuke.github.GHPullRequest> prs = repo.getPullRequests(org.kohsuke.github.GHIssueState.OPEN);
        if (prs.isEmpty()) return "仓库 " + ownerSlashRepo + " 没有打开的 PR。";
        StringBuilder sb = new StringBuilder("仓库 " + ownerSlashRepo + " 的 Open PR:\n");
        int count = 0;
        for (org.kohsuke.github.GHPullRequest pr : prs) {
            if (count >= limit) break;
            sb.append("- #").append(pr.getNumber()).append(" ").append(pr.getTitle());
            sb.append(" (by ").append(pr.getUser().getLogin()).append(")\n");
            count++;
        }
        return sb.toString();
    }

    /** 给 PR 添加评论 */
    @Override
    public String commentPullRequest(String userName, String ownerSlashRepo, int prNumber, String body) throws IOException {
        GitHub github = getClient(userName);
        GHRepository repo = github.getRepository(ownerSlashRepo);
        org.kohsuke.github.GHPullRequest pr = repo.getPullRequest(prNumber);
        GHIssueComment comment = pr.comment(body);
        return "PR 评论成功,PR #" + prNumber + "\n评论链接: " + comment.getHtmlUrl();
    }

    /** 给别人的仓库点 star。
     *  kohsuke 1.327 未暴露 star 方法,这里用 RestTemplate 直接调
     *  GitHub REST API: PUT /user/starred/{owner}/{repo} (幂等,重复 star 也返回 204) */
    @Override
    public String starRepository(String userName, String ownerSlashRepo) throws IOException {
        GitHub github = getClient(userName);
        // 先确认仓库存在(404 会抛出)
        GHRepository repo = github.getRepository(ownerSlashRepo);

        String plainToken = getPlainToken(userName);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("Authorization", "Bearer " + plainToken);
        headers.set("Accept", "application/vnd.github+json");
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);

        String url = "https://api.github.com/user/starred/" + repo.getOwnerName() + "/" + repo.getName();
        restTemplate.exchange(url, org.springframework.http.HttpMethod.PUT,
                new org.springframework.http.HttpEntity<>(headers), String.class);
        return "成功 star 仓库 " + repo.getFullName() + " ⭐";
    }

    /** 取明文 Token(内部使用,仅用于 kohsuke 未覆盖的 REST 直调场景) */
    private String getPlainToken(String userName) {
        GitHubToken token = mongoTemplate.findById(userName, GitHubToken.class);
        if (token == null) throw new IllegalStateException("尚未绑定 GitHub Token");
        return aesCryptoUtil.decrypt(token.getEncryptedToken());
    }

    /** 查询某用户/组织的基本信息(不限于自己) */
    @Override
    public String getUserInfo(String userName, String targetLogin) throws IOException {
        GitHub github = getClient(userName);
        GHUser user = github.getUser(targetLogin);
        StringBuilder sb = new StringBuilder();
        sb.append("GitHub 用户: ").append(user.getLogin()).append("\n");
        sb.append("昵称: ").append(safe(user.getName())).append("\n");
        sb.append("Bio: ").append(safe(user.getBio())).append("\n");
        sb.append("公司: ").append(safe(user.getCompany())).append("\n");
        sb.append("位置: ").append(safe(user.getLocation())).append("\n");
        sb.append("博客: ").append(safe(user.getBlog())).append("\n");
        sb.append("公开仓库数: ").append(user.getPublicRepoCount()).append("\n");
        sb.append("关注者: ").append(user.getFollowersCount()).append("\n");
        sb.append("主页: ").append(user.getHtmlUrl()).append("\n");
        return sb.toString();
    }

    // ==================== 工具方法 ====================

    private static String safe(Object o) {
        return o == null ? "无" : String.valueOf(o);
    }

    /** 把 IOException 的友好提示提取出来,供工具层直接返回给 AI */
    @Override
    public String friendlyError(String userName, Exception e) {
        if (e instanceof IllegalStateException) {
            return "GitHub 未就绪: " + e.getMessage();
        }
        if (e instanceof IOException) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("401")) {
                markDisabledIfNeeded(userName);
                return "GitHub Token 已失效(401),请重新绑定。";
            }
            if (msg.contains("403") || msg.contains("rate limit")) {
                return "GitHub API 速率限制或权限不足: " + msg;
            }
            if (msg.contains("404")) {
                return "GitHub 资源不存在(404),请检查 owner/repo 拼写。";
            }
            return "GitHub 请求失败: " + msg;
        }
        return "GitHub 操作异常: " + e.getMessage();
    }

    // kohsuke 的 GHIssueState 枚举适配(避免直接依赖特定枚举值)
    private static final class GHIssueStateAdapter {
        static org.kohsuke.github.GHIssueState open() {
            return org.kohsuke.github.GHIssueState.OPEN;
        }
    }
}
