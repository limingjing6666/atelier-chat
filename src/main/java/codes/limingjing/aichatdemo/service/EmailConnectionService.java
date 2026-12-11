package codes.limingjing.aichatdemo.service;

import codes.limingjing.aichatdemo.pojo.EmailConnection;
import codes.limingjing.aichatdemo.util.AesCryptoUtil;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Properties;

@Service
public class EmailConnectionService {
    private final MongoTemplate mongo;
    private final Session smtp;
    private final String defaultEmail;
    private final String defaultCode;
    private final AesCryptoUtil crypto;

    public EmailConnectionService(
            MongoTemplate mongo,
            @Value("${qqemail.smtp.host}") String host,
            @Value("${qqemail.smtp.port}") int port,
            @Value("${qqemail.from.email}") String defaultEmail,
            @Value("${qqemail.auth.code}") String defaultCode,
            @Value("${qqemail.connection.master-key}") String masterKey) {
        this.mongo = mongo;
        this.defaultEmail = defaultEmail;
        this.defaultCode = defaultCode;
        this.crypto = masterKey.isBlank() ? null : new AesCryptoUtil(masterKey);

        Properties properties = new Properties();
        properties.setProperty("mail.smtp.host", host);
        properties.setProperty("mail.smtp.port", Integer.toString(port));
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.ssl.enable", "true");
        properties.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        properties.setProperty("mail.smtp.connectiontimeout", "10000");
        properties.setProperty("mail.smtp.timeout", "10000");
        properties.setProperty("mail.smtp.writetimeout", "10000");
        this.smtp = Session.getInstance(properties);
    }

    public String connectedEmail(String userName) {
        EmailConnection account = mongo.findById(userName, EmailConnection.class);
        return account == null ? null : account.email();
    }

    public String connect(String userName, String email, String code) throws MessagingException {
        if (crypto == null) {
            throw new IllegalStateException("站点尚未配置邮箱连接");
        }
        String address = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (!address.matches("[a-z0-9][a-z0-9._-]{0,63}@qq\\.com") || code == null || code.isBlank()) {
            throw new IllegalArgumentException("请输入 QQ 邮箱地址和 SMTP 授权码");
        }
        String authCode = code.strip();
        try (var transport = smtp.getTransport("smtp")) {
            transport.connect(address, authCode);
        }
        mongo.save(new EmailConnection(userName, address, crypto.encrypt(authCode)));
        return address;
    }

    public void disconnect(String userName) {
        mongo.remove(Query.query(Criteria.where("_id").is(userName)), EmailConnection.class);
    }

    public String send(String userName, String to, String subject, String content) throws MessagingException {
        EmailConnection account = mongo.findById(userName, EmailConnection.class);
        if (account != null && crypto == null) {
            throw new IllegalStateException("站点尚未配置邮箱连接");
        }
        String from = account == null ? defaultEmail : account.email();
        String code = account == null ? defaultCode : crypto.decrypt(account.encryptedCode());
        MimeMessage message = new MimeMessage(smtp);
        message.setFrom(new InternetAddress(from, true));
        message.setRecipient(Message.RecipientType.TO, new InternetAddress(to, true));
        message.setSubject(subject, "UTF-8");
        message.setText(content, "UTF-8");
        Transport.send(message, from, code);
        return from;
    }
}
