package codes.limingjing.aichatdemo.functioncall;

import codes.limingjing.aichatdemo.service.EmailConnectionService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import jakarta.mail.MessagingException;
import org.springframework.stereotype.Component;

@Component("emailTools")
public class EmailTools {
    private final ToolSessionResolver sessions;
    private final EmailConnectionService mail;

    public EmailTools(ToolSessionResolver sessions, EmailConnectionService mail) {
        this.sessions = sessions;
        this.mail = mail;
    }

    @Tool(name = "sendEmail", value =
            "仅在用户明确要求发信且收件人邮箱明确时使用。优先使用用户已连接的 QQ 邮箱，否则使用系统邮箱。仅支持发信。")
    public String sendEmail(
            @ToolMemoryId String sessionId,
            @P("收件人邮箱地址") String toEmail,
            @P("邮件主题") String subject,
            @P("邮件正文，纯文本") String content) {
        String userName = sessions.resolveUserName(sessionId);
        if (userName == null) {
            return "发送失败：当前会话无法识别发件账号";
        }
        try {
            String from = mail.send(userName, toEmail, subject, content);
            return "邮件发送成功！\n发件人：" + from + "\n收件人：" + toEmail + "\n主题：" + subject;
        } catch (MessagingException | IllegalStateException e) {
            return "发送失败：请检查收件人地址及发件邮箱的授权状态";
        }
    }
}
