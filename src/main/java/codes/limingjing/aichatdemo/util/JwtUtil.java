package codes.limingjing.aichatdemo.util;

import codes.limingjing.aichatdemo.constant.JwtSecretConstant;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.Map;

/**
 * JWT 工具类。
 *
 * JJWT 0.12+ API 改动总结(从 0.9.1 升级过来):
 *   - Jwts.builder() 的 .setClaims() / .setExpiration()  →  改成 .claims() / .expiration()
 *   - .signWith(algorithm, keyBytes)                 →  改成 .signWith(SecretKey 对象)
 *   - Jwts.parser().setSigningKey(keyBytes)           →  改成 .verifyWith(SecretKey 对象)
 *   - .parseClaimsJws(token).getBody()                →  改成 .parseSignedClaims(token).getPayload()
 *
 * 密钥处理:
 *   0.12+ 强制要求 HS256 密钥 ≥ 32 字节、HS384 ≥ 48、HS512 ≥ 64,
 *   不够就抛 WeakKeyException。
 *   为了让任何长度的密钥字符串都能用(项目里写死的 "limingjing6666" 只有 13 字节),
 *   这里用 SHA-256 把任意输入哈希成 32 字节,作为最终密钥。
 *   升级建议:把密钥抽到 application.yaml,别再写死。
 */
public class JwtUtil {

    /**
     * 把任意长度字符串密钥转成 32 字节 SecretKey(适配 HS256 最低要求)。
     * 用 SHA-256 派生,而不是直接用密钥字节,这样:
     *   - 密钥不需要凑够 32 字节也能用
     *   - 同样输入字符串永远得到同样 32 字节(确定性)
     *   - 比裸字符串安全一点(增加了一次哈希,防字典攻击)
     */
    private static SecretKey deriveKey(String secretKey) {
        try {
            byte[] hash = MessageDigest.getInstance(JwtSecretConstant.HASH_ALGORITHM)
                    .digest(secretKey.getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 是 JVM 必带的算法,这里理论上不会触发
            throw new IllegalStateException(JwtSecretConstant.HASH_ALGORITHM + "算法不可用", e);
        }
    }

    /**
     * 生成 JWT。
     *
     * @param secretKey 任意长度的密钥字符串
     * @param ttlMillis 过期时间(毫秒)
     * @param claims    自定义 claims(会塞进 JWT payload)
     * @return 签名后的 JWT 字符串
     */
    public static String createJWT(String secretKey, long ttlMillis, Map<String, Object> claims) {
        long expMillis = System.currentTimeMillis() + ttlMillis;
        Date exp = new Date(expMillis);

        return Jwts.builder()
                .claims(claims)                                  // 0.12+ 用 claims()
                .expiration(exp)                                 // 0.12+ 用 expiration()
                .signWith(deriveKey(secretKey), Jwts.SIG.HS256)  // 0.12+ 直接指定算法常量
                .compact();
    }

    /**
     * 解析并校验 JWT,失败抛 JwtException 子类。
     *
     * @param secretKey 与生成时一致的密钥字符串
     * @param token      客户端传来的 JWT
     * @return 解码后的 Claims(payload)
     */
    public static Claims parseJWT(String secretKey, String token) {
        return Jwts.parser()
                .verifyWith(deriveKey(secretKey))    // 0.12+ 用 verifyWith()
                .build()
                .parseSignedClaims(token)             // 0.12+ 用 parseSignedClaims()
                .getPayload();                        // 0.12+ 用 getPayload()
    }
}