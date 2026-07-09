package mom.yhh.irisnotes.service.impl;

import lombok.RequiredArgsConstructor;
import mom.yhh.irisnotes.service.TokenService;
import mom.yhh.irisnotes.util.JwtUtil;
import mom.yhh.irisnotes.util.RedisKeys;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * TokenService 实现：JWT + Redis SSO。
 */
@Service
@RequiredArgsConstructor
public class TokenServiceImpl implements TokenService {

    private final JwtUtil jwtUtil;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public String issue(Long userId, String username) {
        String token = jwtUtil.generate(userId, username);
        stringRedisTemplate.opsForValue().set(
                RedisKeys.ssoToken(userId), token,
                jwtUtil.getExpireMillis(), TimeUnit.MILLISECONDS);
        return token;
    }

    @Override
    public Long verify(String token) {
        Long userId = jwtUtil.getUserId(token);
        if (userId == null) {
            return null;
        }
        String cached = stringRedisTemplate.opsForValue().get(RedisKeys.ssoToken(userId));
        if (cached == null || !cached.equals(token)) {
            return null;
        }
        return userId;
    }

    @Override
    public void invalidate(Long userId) {
        stringRedisTemplate.delete(RedisKeys.ssoToken(userId));
    }
}
