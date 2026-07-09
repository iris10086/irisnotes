package mom.yhh.irisnotes.service.impl;

import mom.yhh.irisnotes.util.JwtUtil;
import mom.yhh.irisnotes.util.RedisKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenServiceImplTest {

    @Mock
    private JwtUtil jwtUtil;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    @InjectMocks
    private TokenServiceImpl tokenService;

    @Test
    void issue_writesRedisWithJwtTtl() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        when(jwtUtil.generate(10001L, "iris")).thenReturn("jwt-token");
        when(jwtUtil.getExpireMillis()).thenReturn(7_200_000L);

        String token = tokenService.issue(10001L, "iris");

        assertEquals("jwt-token", token);
        verify(valueOps).set(eq(RedisKeys.ssoToken(10001L)), eq("jwt-token"),
                eq(7_200_000L), eq(TimeUnit.MILLISECONDS));
    }

    @Test
    void verify_success_whenTokenMatchesRedis() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        when(jwtUtil.getUserId("jwt-token")).thenReturn(10001L);
        when(valueOps.get(RedisKeys.ssoToken(10001L))).thenReturn("jwt-token");

        Long userId = tokenService.verify("jwt-token");

        assertEquals(10001L, userId);
    }

    @Test
    void verify_null_whenJwtInvalid() {
        when(jwtUtil.getUserId("bad")).thenReturn(null);

        assertNull(tokenService.verify("bad"));
    }

    @Test
    void verify_null_whenRedisMissing() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        when(jwtUtil.getUserId("jwt-token")).thenReturn(10001L);
        when(valueOps.get(RedisKeys.ssoToken(10001L))).thenReturn(null);

        assertNull(tokenService.verify("jwt-token"));
    }

    @Test
    void verify_null_whenTokenMismatch_kickedOut() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        when(jwtUtil.getUserId("old-token")).thenReturn(10001L);
        when(valueOps.get(RedisKeys.ssoToken(10001L))).thenReturn("new-token");

        assertNull(tokenService.verify("old-token"));
    }

    @Test
    void invalidate_deletesRedisKey() {
        tokenService.invalidate(10001L);

        verify(stringRedisTemplate).delete(RedisKeys.ssoToken(10001L));
    }
}
