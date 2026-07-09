package mom.yhh.irisnotes.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具：签发/解析。payload 携带 userId、username、exp。
 * 见 doc/user-module-design.md 1.2。
 */
@Slf4j
@Component
public class JwtUtil {

    private final SecretKey secretKey;

    /** 过期时间（分钟） */
    private final long expireMinutes;

    public JwtUtil(@Value("${irisnotes.jwt.secret}") String secret,
                   @Value("${irisnotes.jwt.expire-minutes}") long expireMinutes) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMinutes = expireMinutes;
    }

    /**
     * 过期时长（毫秒），用于设置 Redis TTL 与 JWT 一致。
     */
    public long getExpireMillis() {
        return expireMinutes * 60 * 1000;
    }

    /**
     * 签发 JWT。
     */
    public String generate(Long userId, String username) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + getExpireMillis());
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("userId", userId)
                .claim("username", username)
                .issuedAt(now)
                .expiration(expiration)
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析并验签，返回 Claims；无效/过期抛异常。
     */
    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从 token 中提取 userId，解析失败返回 null。
     */
    public Long getUserId(String token) {
        try {
            return parse(token).get("userId", Long.class);
        } catch (Exception e) {
            log.debug("jwt parse failed: {}", e.getMessage());
            return null;
        }
    }
}
