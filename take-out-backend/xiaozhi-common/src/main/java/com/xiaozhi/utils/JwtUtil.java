package com.xiaozhi.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

public class JwtUtil {

    /**
     * 生成带有效期的 JWT，使用 HS256 对称密钥签名。
     *
     * @param secretKey JWT 签名密钥
     * @param ttlMillis 有效时长，单位为毫秒
     * @param claims    自定义声明，例如用户 ID
     * @return 签名后的 JWT 字符串
     */
    public static String createJWT(String secretKey, long ttlMillis, Map<String, Object> claims) {
        // 指定签名的时候使用的签名算法，也就是header那部分
        SignatureAlgorithm signatureAlgorithm = SignatureAlgorithm.HS256;

        // 计算 JWT 的到期时间
        long expMillis = System.currentTimeMillis() + ttlMillis;
        Date exp = new Date(expMillis);

        // 设置jwt的body
        JwtBuilder builder = Jwts.builder()
            // 先写入自定义声明，再设置标准声明，避免覆盖令牌 ID 和有效期。
            .setClaims(claims)
            .setId(java.util.UUID.randomUUID().toString())
            // 设置签名使用的签名算法和签名使用的密钥
            .signWith(signatureAlgorithm, secretKey.getBytes(StandardCharsets.UTF_8))
            // 设置过期时间
            .setExpiration(exp);

        return builder.compact();
    }

    /**
     * 解析 JWT 并验证签名和有效期。
     *
     * @param secretKey 服务端签名密钥，不得暴露给客户端
     * @param token     待验证的 JWT
     * @return 验证通过后的声明
     */
    public static Claims parseJWT(String secretKey, String token) {
        // 得到DefaultJwtParser
        Claims claims = Jwts.parser()
            // 设置验证签名使用的密钥
            .setSigningKey(secretKey.getBytes(StandardCharsets.UTF_8))
            // 设置需要解析的jwt
            .parseClaimsJws(token)
            .getBody();
        return claims;
    }
}
