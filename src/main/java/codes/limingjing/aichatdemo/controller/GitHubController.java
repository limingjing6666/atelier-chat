package codes.limingjing.aichatdemo.controller;

import codes.limingjing.aichatdemo.Common.BaseContext;
import codes.limingjing.aichatdemo.pojo.GitHubToken;
import codes.limingjing.aichatdemo.service.GitHubService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * GitHub Token 绑定管理接口。
 *
 * 路径:/v1/api/github/**
 * 已纳入 JWT 拦截器(非 /v1/api/user/**),调用需带 authentication 头。
 */
@RestController
@RequestMapping("/v1/api/github")
@Slf4j
public class GitHubController {

    @Autowired
    private GitHubService gitHubService;

    /** 绑定/更新 Token。请求体: {"token":"ghp_xxx 或 github_pat_xxx"} */
    @PostMapping("/bind")
    public Map<String, Object> bind(@RequestBody Map<String, String> body) {
        Map<String, Object> result = new HashMap<>();
        String userName = BaseContext.getCurrentUserName();
        String token = body.get("token");
        if (token == null || token.isBlank()) {
            result.put("success", false);
            result.put("message", "token 不能为空");
            return result;
        }
        try {
            GitHubToken saved = gitHubService.bindToken(userName, token.trim());
            result.put("success", true);
            result.put("message", "绑定成功");
            result.put("githubLogin", saved.getGithubLogin());
        } catch (Exception e) {
            log.warn("用户 {} 绑定 GitHub Token 失败", userName, e);
            result.put("success", false);
            result.put("message", "Token 无效或网络异常: " + e.getMessage());
        }
        return result;
    }

    /** 解绑 */
    @DeleteMapping("/bind")
    public Map<String, Object> unbind() {
        String userName = BaseContext.getCurrentUserName();
        gitHubService.unbindToken(userName);
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "已解绑");
        return result;
    }

    /** 查询绑定状态 */
    @GetMapping("/status")
    public Map<String, Object> status() {
        String userName = BaseContext.getCurrentUserName();
        GitHubToken token = gitHubService.getTokenInfo(userName);
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        if (token == null) {
            result.put("bound", false);
        } else {
            result.put("bound", true);
            result.put("githubLogin", token.getGithubLogin());
            result.put("enabled", token.getEnabled());
            result.put("createTime", token.getCreateTime());
            result.put("lastCheckTime", token.getLastCheckTime());
        }
        return result;
    }

    /** 测试当前 Token 是否可用(顺便刷新缓存) */
    @GetMapping("/test")
    public Map<String, Object> test() {
        String userName = BaseContext.getCurrentUserName();
        Map<String, Object> result = new HashMap<>();
        try {
            String profile = gitHubService.getMyProfile(userName);
            result.put("success", true);
            result.put("message", "Token 可用");
            result.put("profile", profile);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", gitHubService.friendlyError(userName, e));
        }
        return result;
    }
}
