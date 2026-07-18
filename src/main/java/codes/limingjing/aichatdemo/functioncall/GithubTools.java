package codes.limingjing.aichatdemo.functioncall;

import codes.limingjing.aichatdemo.service.GitHubService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * GitHub 管理工具集。
 * 用户需先在前端绑定 Fine-grained PAT。所有方法以当前登录用户身份执行。
 * userName 通过 @ToolMemoryId sessionId → ToolSessionResolver 反查(ThreadLocal 在工具线程取不到)。
 */
@Component("githubTools")
public class GithubTools {

    @Autowired
    private GitHubService gitHubService;

    @Autowired
    private ToolSessionResolver sessionResolver;

    @Tool("查询当前登录用户自己的 GitHub 资料（用户名、昵称、Bio、仓库数、关注者数等）。" +
          "何时调用：用户问'我的 GitHub 资料是什么'、'我有哪些信息'等关于自己账号的问题。" +
          "何时不调用：(1) 查询别人的资料（用 getGithubUserInfo）；(2) 用户还没绑定 GitHub Token（应提示去前端绑定）。" +
          "返回：用户的 GitHub profile 信息；失败返回友好错误信息。" +
          "失败处理：若返回 '会话已失效'，告知用户重新登录；若返回权限错误，提示用户检查 Token 绑定。")
    public String getMyGithubProfile(@ToolMemoryId String sessionId) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.getMyProfile(userName);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("查询任意 GitHub 用户或组织的基本信息（公开资料，无需 Token 权限）。" +
          "何时调用：用户问某个 GitHub 账号的信息，如'XX 是谁'、'看看 microsoft 这个组织'。" +
          "何时不调用：(1) 查询当前用户自己（用 getMyGithubProfile）；(2) 查询仓库详情（用 getGithubRepositoryInfo）；(3) 用户只是问 GitHub 这个平台本身。" +
          "参数 login：GitHub 用户名或组织名，如 'torvalds'、'microsoft'。" +
          "返回：目标账号的 profile 信息；失败返回友好错误。" +
          "失败处理：若返回 404，告知用户该账号不存在；其他错误提示用户稍后重试。")
    public String getGithubUserInfo(
            @ToolMemoryId String sessionId,
            @P("目标 GitHub 用户名或组织名(login),如 'torvalds' 或 'microsoft'") String login) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.getUserInfo(userName, login);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("列出当前登录用户自己的 GitHub 仓库（按更新时间倒序）。" +
          "何时调用：用户问'我有哪些仓库'、'我最近创建了什么 repo'。" +
          "何时不调用：(1) 查询某个具体仓库详情（用 getGithubRepositoryInfo）；(2) 查询别人的仓库（本工具不支持，建议用户去 GitHub 网页看）。" +
          "参数 limit：返回数量，默认 10，最大 30。可选参数。" +
          "返回：仓库名、描述、stars、语言、最近更新时间列表；失败返回友好错误。" +
          "失败处理：若返回 '会话已失效'，告知用户重新登录。")
    public String listMyGithubRepositories(
            @ToolMemoryId String sessionId,
            @P("最多返回的仓库数量,默认 10") Integer limit) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.listMyRepositories(userName, limit == null || limit <= 0 ? 10 : Math.min(limit, 30));
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("查看指定 GitHub 仓库的详细信息（stars、forks、issue 数、语言、描述等）。" +
          "何时调用：用户问'XX 仓库有多少 stars'、'看看 langchain 这个仓库'。" +
          "何时不调用：(1) 查询仓库的 Issue/PR（用对应工具）；(2) 查询用户或组织资料（用 getGithubUserInfo）；(3) 查询自己的仓库列表（用 listMyGithubRepositories）。" +
          "参数 ownerSlashRepo：仓库全名，格式 'owner/repo'，如 'langchain-ai/langchain'。" +
          "返回：仓库详情；失败返回友好错误。" +
          "失败处理：若返回 404，告知用户仓库不存在或拼写有误。")
    public String getGithubRepositoryInfo(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo',如 'langchain-ai/langchain'") String ownerSlashRepo) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.getRepositoryInfo(userName, ownerSlashRepo);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("列出指定 GitHub 仓库当前处于打开（open）状态的 Issue。" +
          "何时调用：用户问'XX 仓库有什么 issue'、'看看最近的 issue'。" +
          "何时不调用：(1) 创建 Issue（用 createGithubIssue）；(2) 给 Issue 评论（用 commentGithubIssue）；(3) 查询已关闭的 Issue（本工具不支持）。" +
          "参数 ownerSlashRepo：仓库全名，格式 'owner/repo'。" +
          "参数 limit：返回数量，默认 10，最大 30。" +
          "返回：Issue 列表（编号、标题、状态、作者）；失败返回友好错误。" +
          "失败处理：若返回 404，告知用户仓库不存在；若返回 403，告知用户无权访问该仓库。")
    public String listGithubIssues(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("最多返回数量,默认 10") Integer limit) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.listIssues(userName, ownerSlashRepo, limit == null || limit <= 0 ? 10 : Math.min(limit, 30));
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("在指定 GitHub 仓库创建一个新 Issue（写操作，需要用户对该仓库有写权限）。" +
          "何时调用：用户明确要求'帮我在 XX 仓库提个 issue'、'给这个仓库报个 bug'。" +
          "何时不调用：(1) 用户只是想看看 issue（用 listGithubIssues）；(2) 用户没明确指定仓库；(3) 用户只是闲聊提到 issue。" +
          "参数 ownerSlashRepo：仓库全名，格式 'owner/repo'。" +
          "参数 title：Issue 标题，简洁明确。" +
          "参数 body：Issue 正文，支持 Markdown。" +
          "返回：成功返回新 Issue 的链接；失败返回友好错误。" +
          "失败处理：若返回 403，告知用户无写权限；若返回 422，告知用户标题不能为空。")
    public String createGithubIssue(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("Issue 标题") String title,
            @P("Issue 正文,支持 Markdown") String body) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.createIssue(userName, ownerSlashRepo, title, body);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("给指定 GitHub 仓库的某个 Issue 添加评论（写操作，需要写权限）。" +
          "何时调用：用户明确要求'在 XX issue 评论一下'、'回复那个 issue'。" +
          "何时不调用：(1) 创建新 Issue（用 createGithubIssue）；(2) 用户没指定 issue 编号；(3) 给 PR 评论（用 commentGithubPullRequest）。" +
          "参数 ownerSlashRepo：仓库全名，格式 'owner/repo'。" +
          "参数 issueNumber：Issue 编号，纯数字，如 123。" +
          "参数 body：评论内容，支持 Markdown。" +
          "返回：成功返回评论链接；失败返回友好错误。" +
          "失败处理：若返回 404，告知用户 Issue 不存在；若返回 403，告知用户无写权限。")
    public String commentGithubIssue(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("Issue 编号(纯数字,如 123)") int issueNumber,
            @P("评论内容,支持 Markdown") String body) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.commentIssue(userName, ownerSlashRepo, issueNumber, body);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("列出指定 GitHub 仓库当前处于打开（open）状态的 Pull Request。" +
          "何时调用：用户问'XX 仓库有什么 PR'、'看看最近的 pull request'。" +
          "何时不调用：(1) 列出 Issue（用 listGithubIssues）；(2) 给 PR 评论（用 commentGithubPullRequest）；(3) 查询已关闭的 PR（本工具不支持）。" +
          "参数 ownerSlashRepo：仓库全名，格式 'owner/repo'。" +
          "参数 limit：返回数量，默认 10，最大 30。" +
          "返回：PR 列表（编号、标题、作者、分支）；失败返回友好错误。" +
          "失败处理：若返回 404，告知用户仓库不存在。")
    public String listGithubPullRequests(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("最多返回数量,默认 10") Integer limit) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.listPullRequests(userName, ownerSlashRepo, limit == null || limit <= 0 ? 10 : Math.min(limit, 30));
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("给指定 GitHub 仓库的某个 Pull Request 添加评论（写操作，需要写权限）。" +
          "何时调用：用户明确要求'在 XX PR 评论一下'、'回复那个 pull request'。" +
          "何时不调用：(1) 给 Issue 评论（用 commentGithubIssue）；(2) 用户没指定 PR 编号；(3) 创建 PR（本工具不支持）。" +
          "参数 ownerSlashRepo：仓库全名，格式 'owner/repo'。" +
          "参数 prNumber：PR 编号，纯数字。" +
          "参数 body：评论内容，支持 Markdown。" +
          "返回：成功返回评论链接；失败返回友好错误。" +
          "失败处理：若返回 404，告知用户 PR 不存在；若返回 403，告知用户无写权限。")
    public String commentGithubPullRequest(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo,
            @P("PR 编号(纯数字)") int prNumber,
            @P("评论内容,支持 Markdown") String body) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.commentPullRequest(userName, ownerSlashRepo, prNumber, body);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("给指定的 GitHub 仓库点 Star（写操作，需要用户已登录 GitHub）。" +
          "何时调用：用户明确说'帮我 star 这个仓库'、'给 XX 点赞'。" +
          "何时不调用：(1) 查询仓库信息（用 getGithubRepositoryInfo）；(2) 用户只是表达喜欢但没要求操作；(3) 用户要 unstar（本工具不支持）。" +
          "参数 ownerSlashRepo：仓库全名，格式 'owner/repo'。" +
          "返回：成功返回确认信息；失败返回友好错误。" +
          "失败处理：若返回 404，告知用户仓库不存在；若返回 403，告知用户 Token 权限不足。")
    public String starGithubRepository(
            @ToolMemoryId String sessionId,
            @P("仓库全名,格式 'owner/repo'") String ownerSlashRepo) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.starRepository(userName, ownerSlashRepo);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }
}
