package codes.limingjing.aichatdemo.Util;

import org.mindrot.jbcrypt.BCrypt;

public class BCryptUtil {
    // 加密密码，BCrypt.gensalt() 会自动生成并嵌入随机盐值
    public static String encodePassword(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt());
    }

    // 验证密码是否匹配
    public static boolean verifyPassword(String plainPassword, String hashedPassword) {
        return BCrypt.checkpw(plainPassword, hashedPassword);
    }
}
