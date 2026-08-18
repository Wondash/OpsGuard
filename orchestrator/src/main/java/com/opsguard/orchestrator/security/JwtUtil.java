package com.opsguard.orchestrator.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具：签发与校验 Token（HS256 + 声明 username / role）。
 * <p>配合 {@code app.security.enabled=true} 时的登录与鉴权。默认使用配置的密钥，
 * 实际生产应由环境变量管理 secret 并保证足够长度。
 */
@Component
public class JwtUtil {

    /** 默认密钥（demo；生产必须通过环境变量/配置覆盖） */
    private static final String DEFAULT_SECRET = "opsguard-demo-secret-key-please-change-in-prod-0123456789";

    private final SecretKey key;
    private final long expireMs;

    public JwtUtil(@Value("${app.security.jwt-secret:opsguard-demo-secret-key-please-change-in-prod-0123456789}") String secret,
                   @Value("${app.security.jwt-expire-ms:3600000}") long expireMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMs = expireMs;
    }

    /** 签发 token */
    public String generate(String username, String role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(username)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMs))
                .signWith(key)
                .compact();
    }

    /**
     * 解析并校验 token；无效（过期/签名不符）时返回 null。
     *
     * @return Claims（含 subject 与 role）；无效返回 null
     */
    public Claims parse(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            return null;   // 过期 / 格式错误 / 篡改 → 视为无效
        }
    }
}
