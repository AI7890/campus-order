package com.xiaozhi.security;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordHash {

    public static String hash(String raw) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            return (
                "pbkdf2$600000$" +
                Base64.getEncoder().encodeToString(salt) +
                "$" +
                Base64.getEncoder().encodeToString(derive(raw, salt, 600000))
            );
        } catch (Exception e) {
            throw new IllegalStateException("密码处理失败");
        }
    }

    private static byte[] derive(String raw, byte[] salt, int n) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(raw.toCharArray(), salt, n, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    public static boolean matches(String raw, String saved) {
        if (raw == null || raw.length() > 128 || saved == null) return false;
        try {
            if (saved.matches("[a-fA-F0-9]{32}")) return MessageDigest.isEqual(
                org.springframework.util.DigestUtils.md5DigestAsHex(
                    raw.getBytes(StandardCharsets.UTF_8)
                ).getBytes(StandardCharsets.UTF_8),
                saved.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
            );
            String[] p = saved.split("\\$");
            if (p.length != 4 || !p[0].equals("pbkdf2") || !p[1].equals("600000")) return false;
            return MessageDigest.isEqual(
                derive(raw, Base64.getDecoder().decode(p[2]), 600000),
                Base64.getDecoder().decode(p[3])
            );
        } catch (Exception e) {
            return false;
        }
    }

    public static String stamp(String saved) {
        try {
            return Base64.getEncoder().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(saved.getBytes(StandardCharsets.UTF_8))
            );
        } catch (Exception e) {
            throw new IllegalStateException();
        }
    }
}
