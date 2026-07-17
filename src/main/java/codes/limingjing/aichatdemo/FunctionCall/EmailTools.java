package codes.limingjing.aichatdemo.FunctionCall;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * 邮件工具:通过 QQ 邮箱 SMTP 发信。
 */
@Component("emailTools")
public class EmailTools {

    @Value("${qqemail.smtp.host}")
    private String SMTP_HOST;
    @Value("${qqemail.smtp.port}")
    private String SMTP_PORT;
    @Value("${qqemail.from.email}")
    private String FROM_EMAIL;
    @Value("${qqemail.auth.code}")
    private String AUTH_CODE;

    @Tool(name = "sendEmail", value = "用于发邮件的工具")
    public String sendEmail(
            @P("收件人邮箱地址") String toEmail,
            @P("邮件主题") String subject,
            @P("邮件正文内容") String content) {
        Properties props = new Properties();
        props.put("mail.smtp.host", SMTP_HOST);
        props.put("mail.smtp.port", SMTP_PORT);
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.enable", "true");
        props.put("mail.smtp.socketFactory.class", "jakarta.net.ssl.SSLSocketFactory");
        Authenticator authenticator = new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(FROM_EMAIL, AUTH_CODE);
            }
        };

        Session session = Session.getInstance(props, authenticator);

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(FROM_EMAIL));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
            message.setSubject(subject);
            message.setText(content);
            message.setSentDate(new java.util.Date());

            Transport.send(message);
            return "邮件发送成功！\n收件人：" + toEmail + "\n主题：" + subject;

        } catch (MessagingException e) {
            return "发送失败：" + e.getMessage();
        }
    }
}
