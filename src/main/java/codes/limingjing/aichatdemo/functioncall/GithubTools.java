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

    @Tool("查询当前用户自己的 GitHub 资料(用户名、昵称、Bio、仓库数、关注者等)")
    public String getMyGithubProfile(@ToolMemoryId String sessionId) {
        String userName = sessionResolver.resolveUserName(sessionId);
        if (userName == null) return "会话已失效,无法调用 GitHub 工具。";
        try {
            return gitHubService.getMyProfile(userName);
        } catch (Exception e) {
            return gitHubService.friendlyError(userName, e);
        }
    }

    @Tool("查询任意 GitHub 用户或组织的基本信息。当用户问起某个 GitHub 账号资料时调用。")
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

    @Tool("列出当前用户自己的 GitHub 仓库。当用户问'我有哪些仓库'时调用。")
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

    @Tool("查看指定 GitHub 仓库的详细信息(stars、forks、issue 数、语言等)。")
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

    @Tool("列出指定仓库当前处于打开状态的 Issue。")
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

    @Tool("在指定 GitHub 仓库创建一个新 Issue。需要用户有该仓库的写权限。")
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

    @Tool("给指定仓库的某个 Issue 添加评论。")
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

    @Tool("列出指定仓库当前处于打开状态的 Pull Request。")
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

    @Tool("给指定仓库的某个 Pull Request 添加评论。")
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

    @Tool("给指定的 GitHub 仓库点 Star。当用户说'帮我 star 这个仓库'时调用。")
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
