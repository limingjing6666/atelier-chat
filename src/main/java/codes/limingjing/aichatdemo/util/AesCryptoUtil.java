package codes.limingjing.aichatdemo.util;

import codes.limingjing.aichatdemo.constant.JwtSecretConstant;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-GCM 加解密工具。
 * 用于对用户绑定的 GitHub Personal Access Token 做对称加密后入库。
 *
 * 密文格式:Base64(iv || ciphertext+tag)
 * 主密钥来自 application.yaml 的 github.master-key,经 SHA-256 派生为 32 字节 AES-256 密钥。
 */
public class AesCryptoUtil {

    private static final String AES = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;      // GCM 推荐 12 字节
    private static final int TAG_BITS = 128;

    private final SecretKeySpec keySpec;

    public AesCryptoUtil(String masterKey) {
        try {
            MessageDigest sha = MessageDigest.getInstance(JwtSecretConstant.HASH_ALGORITHM);
            byte[] keyBytes = sha.digest(masterKey.getBytes(StandardCharsets.UTF_8));
            this.keySpec = new SecretKeySpec(keyBytes, AES);
        } catch (Exception e) {
            throw new IllegalStateException("初始化 AES 主密钥失败", e);
        }
    }

    /** 加密并返回 Base64 字符串 */
    public String encrypt(String plain) {
        if (plain == null) return null;
        try {
            byte[] iv = new byte[IV_LENGTH];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));

            byte[] combined = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherText, 0, combined, iv.length, cipherText.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new IllegalStateException("加密失败", e);
        }
    }

    /** 解密 Base64 密文字符串 */
    public String decrypt(String ciphered) {
        if (ciphered == null) return null;
        try {
            byte[] combined = Base64.getDecoder().decode(ciphered);
            byte[] iv = new byte[IV_LENGTH];
            byte[] cipherText = new byte[combined.length - IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
            System.arraycopy(combined, IV_LENGTH, cipherText, 0, cipherText.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("解密失败(密钥错误或密文损坏)", e);
        }
    }
}
