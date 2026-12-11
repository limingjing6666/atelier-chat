package codes.limingjing.aichatdemo.pojo;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("email_connections")
public record EmailConnection(@Id String userName, String email, String encryptedCode) {
}
