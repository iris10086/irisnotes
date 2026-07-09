package mom.yhh.irisnotes.service.impl;

import mom.yhh.irisnotes.common.BizException;
import mom.yhh.irisnotes.common.ErrorCode;
import mom.yhh.irisnotes.dto.req.DeregisterReq;
import mom.yhh.irisnotes.dto.req.LoginReq;
import mom.yhh.irisnotes.dto.req.RegisterReq;
import mom.yhh.irisnotes.dto.req.SendCodeReq;
import mom.yhh.irisnotes.dto.req.UpdateProfileReq;
import mom.yhh.irisnotes.dto.resp.LoginResp;
import mom.yhh.irisnotes.dto.resp.UserInfoResp;
import mom.yhh.irisnotes.entity.User;
import mom.yhh.irisnotes.mapper.UserMapper;
import mom.yhh.irisnotes.service.MailService;
import mom.yhh.irisnotes.service.TokenService;
import mom.yhh.irisnotes.util.RedisKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class UserServiceImplTest {

    @Mock
    private UserMapper userMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TokenService tokenService;
    @Mock
    private MailService mailService;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private ValueOperations<String, String> stringValueOps;
    @Mock
    private ValueOperations<String, Object> objectValueOps;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(userMapper, passwordEncoder, tokenService,
                mailService, stringRedisTemplate, redisTemplate);
        ReflectionTestUtils.setField(userService, "codeExpireMinutes", 5L);
        ReflectionTestUtils.setField(userService, "codeLimitSeconds", 60L);
        when(stringRedisTemplate.opsForValue()).thenReturn(stringValueOps);
        when(redisTemplate.opsForValue()).thenReturn(objectValueOps);
    }

    // ---------- sendRegisterCode ----------

    @Test
    void sendRegisterCode_success() {
        SendCodeReq req = new SendCodeReq();
        req.setEmail("a@b.com");
        when(userMapper.countByEmail("a@b.com")).thenReturn(0);
        when(stringRedisTemplate.hasKey(RedisKeys.emailLimit("a@b.com"))).thenReturn(false);

        userService.sendRegisterCode(req);

        verify(stringValueOps).set(eq(RedisKeys.registerCode("a@b.com")), anyString(),
                eq(5L), eq(TimeUnit.MINUTES));
        verify(stringValueOps).set(eq(RedisKeys.emailLimit("a@b.com")), eq("1"),
                eq(60L), eq(TimeUnit.SECONDS));
        verify(mailService).sendCode(eq("a@b.com"), anyString(), eq("注册"));
    }

    @Test
    void sendRegisterCode_emailAlreadyRegistered() {
        SendCodeReq req = new SendCodeReq();
        req.setEmail("a@b.com");
        when(userMapper.countByEmail("a@b.com")).thenReturn(1);

        BizException ex = assertThrows(BizException.class, () -> userService.sendRegisterCode(req));
        assertEquals(ErrorCode.EMAIL_ALREADY_REGISTERED, ex.getErrorCode());
        verify(mailService, never()).sendCode(anyString(), anyString(), anyString());
    }

    @Test
    void sendRegisterCode_tooFrequent() {
        SendCodeReq req = new SendCodeReq();
        req.setEmail("a@b.com");
        when(userMapper.countByEmail("a@b.com")).thenReturn(0);
        when(stringRedisTemplate.hasKey(RedisKeys.emailLimit("a@b.com"))).thenReturn(true);

        BizException ex = assertThrows(BizException.class, () -> userService.sendRegisterCode(req));
        assertEquals(ErrorCode.CODE_SEND_TOO_FREQUENT, ex.getErrorCode());
        verify(mailService, never()).sendCode(anyString(), anyString(), anyString());
    }

    // ---------- register ----------

    private RegisterReq buildRegisterReq() {
        RegisterReq req = new RegisterReq();
        req.setUsername("iris");
        req.setNickname("Iris");
        req.setPassword("secret1");
        req.setEmail("a@b.com");
        req.setCode("123456");
        return req;
    }

    @Test
    void register_success() {
        RegisterReq req = buildRegisterReq();
        when(stringValueOps.get(RedisKeys.registerCode("a@b.com"))).thenReturn("123456");
        when(userMapper.countByUsername("iris")).thenReturn(0);
        when(userMapper.countByEmail("a@b.com")).thenReturn(0);
        when(passwordEncoder.encode("secret1")).thenReturn("$2a$hash");
        when(userMapper.insert(any(User.class))).thenAnswer(inv -> {
            inv.getArgument(0, User.class).setId(10001L);
            return 1;
        });

        Long userId = userService.register(req);

        assertEquals(10001L, userId);
        verify(stringRedisTemplate).delete(RedisKeys.registerCode("a@b.com"));
        verify(userMapper).insert(any(User.class));
    }

    @Test
    void register_codeMismatch() {
        RegisterReq req = buildRegisterReq();
        when(stringValueOps.get(RedisKeys.registerCode("a@b.com"))).thenReturn("999999");

        BizException ex = assertThrows(BizException.class, () -> userService.register(req));
        assertEquals(ErrorCode.CODE_INVALID_OR_EXPIRED, ex.getErrorCode());
        verify(userMapper, never()).insert(any());
    }

    @Test
    void register_codeExpired() {
        RegisterReq req = buildRegisterReq();
        when(stringValueOps.get(RedisKeys.registerCode("a@b.com"))).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> userService.register(req));
        assertEquals(ErrorCode.CODE_INVALID_OR_EXPIRED, ex.getErrorCode());
    }

    @Test
    void register_usernameExists() {
        RegisterReq req = buildRegisterReq();
        when(stringValueOps.get(RedisKeys.registerCode("a@b.com"))).thenReturn("123456");
        when(userMapper.countByUsername("iris")).thenReturn(1);

        BizException ex = assertThrows(BizException.class, () -> userService.register(req));
        assertEquals(ErrorCode.USERNAME_ALREADY_EXISTS, ex.getErrorCode());
        verify(userMapper, never()).insert(any());
    }

    @Test
    void register_emailExists() {
        RegisterReq req = buildRegisterReq();
        when(stringValueOps.get(RedisKeys.registerCode("a@b.com"))).thenReturn("123456");
        when(userMapper.countByUsername("iris")).thenReturn(0);
        when(userMapper.countByEmail("a@b.com")).thenReturn(1);

        BizException ex = assertThrows(BizException.class, () -> userService.register(req));
        assertEquals(ErrorCode.EMAIL_ALREADY_REGISTERED, ex.getErrorCode());
        verify(userMapper, never()).insert(any());
    }

    // ---------- login ----------

    private User buildUser() {
        User user = new User();
        user.setId(10001L);
        user.setUsername("iris");
        user.setNickname("Iris");
        user.setPassword("$2a$hash");
        user.setEmail("a@b.com");
        user.setStatus(1);
        return user;
    }

    @Test
    void login_byUsername_success() {
        LoginReq req = new LoginReq();
        req.setAccount("iris");
        req.setPassword("secret1");
        User user = buildUser();
        when(userMapper.selectByUsername("iris")).thenReturn(user);
        when(passwordEncoder.matches("secret1", "$2a$hash")).thenReturn(true);
        when(tokenService.issue(10001L, "iris")).thenReturn("jwt-token");

        LoginResp resp = userService.login(req, "1.2.3.4");

        assertEquals("jwt-token", resp.getToken());
        assertEquals(10001L, resp.getUserId());
        assertEquals("Iris", resp.getNickname());
        verify(userMapper).updateLastLogin(eq(10001L), any(LocalDateTime.class), eq("1.2.3.4"));
    }

    @Test
    void login_byEmail_success() {
        LoginReq req = new LoginReq();
        req.setAccount("a@b.com");
        req.setPassword("secret1");
        User user = buildUser();
        when(userMapper.selectByEmail("a@b.com")).thenReturn(user);
        when(passwordEncoder.matches("secret1", "$2a$hash")).thenReturn(true);
        when(tokenService.issue(10001L, "iris")).thenReturn("jwt-token");

        LoginResp resp = userService.login(req, "1.2.3.4");

        assertEquals("jwt-token", resp.getToken());
        verify(userMapper).selectByEmail("a@b.com");
        verify(userMapper, never()).selectByUsername(anyString());
    }

    @Test
    void login_userNotFound() {
        LoginReq req = new LoginReq();
        req.setAccount("ghost");
        req.setPassword("secret1");
        when(userMapper.selectByUsername("ghost")).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> userService.login(req, "1.2.3.4"));
        assertEquals(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR, ex.getErrorCode());
        verify(tokenService, never()).issue(anyLong(), anyString());
    }

    @Test
    void login_disabled() {
        LoginReq req = new LoginReq();
        req.setAccount("iris");
        req.setPassword("secret1");
        User user = buildUser();
        user.setStatus(0);
        when(userMapper.selectByUsername("iris")).thenReturn(user);

        BizException ex = assertThrows(BizException.class, () -> userService.login(req, "1.2.3.4"));
        assertEquals(ErrorCode.ACCOUNT_DISABLED, ex.getErrorCode());
    }

    @Test
    void login_wrongPassword() {
        LoginReq req = new LoginReq();
        req.setAccount("iris");
        req.setPassword("wrong");
        User user = buildUser();
        when(userMapper.selectByUsername("iris")).thenReturn(user);
        when(passwordEncoder.matches("wrong", "$2a$hash")).thenReturn(false);

        BizException ex = assertThrows(BizException.class, () -> userService.login(req, "1.2.3.4"));
        assertEquals(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR, ex.getErrorCode());
        verify(tokenService, never()).issue(anyLong(), anyString());
    }

    // ---------- updateProfile ----------

    @Test
    void updateProfile_success_withPassword() {
        UpdateProfileReq req = new UpdateProfileReq();
        req.setNickname("NewName");
        req.setPassword("newpass");
        when(passwordEncoder.encode("newpass")).thenReturn("$2a$new");
        when(userMapper.updateSelective(any(User.class))).thenReturn(1);

        userService.updateProfile(10001L, req);

        verify(passwordEncoder).encode("newpass");
        verify(userMapper).updateSelective(any(User.class));
        verify(redisTemplate).delete(RedisKeys.userInfo(10001L));
    }

    @Test
    void updateProfile_allBlank() {
        UpdateProfileReq req = new UpdateProfileReq();

        BizException ex = assertThrows(BizException.class, () -> userService.updateProfile(10001L, req));
        assertEquals(ErrorCode.PARAM_INVALID, ex.getErrorCode());
        verify(userMapper, never()).updateSelective(any());
    }

    @Test
    void updateProfile_userNotFound() {
        UpdateProfileReq req = new UpdateProfileReq();
        req.setNickname("NewName");
        when(userMapper.updateSelective(any(User.class))).thenReturn(0);

        BizException ex = assertThrows(BizException.class, () -> userService.updateProfile(10001L, req));
        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
        verify(redisTemplate, never()).delete(anyString());
    }

    // ---------- sendDeregisterCode ----------

    @Test
    void sendDeregisterCode_success() {
        User user = buildUser();
        when(userMapper.selectById(10001L)).thenReturn(user);
        when(stringRedisTemplate.hasKey(RedisKeys.emailLimit("a@b.com"))).thenReturn(false);

        userService.sendDeregisterCode(10001L);

        verify(stringValueOps).set(eq(RedisKeys.deregisterCode(10001L)), anyString(),
                eq(5L), eq(TimeUnit.MINUTES));
        verify(mailService).sendCode(eq("a@b.com"), anyString(), eq("注销"));
    }

    @Test
    void sendDeregisterCode_userNotFound() {
        when(userMapper.selectById(10001L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> userService.sendDeregisterCode(10001L));
        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void sendDeregisterCode_tooFrequent() {
        User user = buildUser();
        when(userMapper.selectById(10001L)).thenReturn(user);
        when(stringRedisTemplate.hasKey(RedisKeys.emailLimit("a@b.com"))).thenReturn(true);

        BizException ex = assertThrows(BizException.class, () -> userService.sendDeregisterCode(10001L));
        assertEquals(ErrorCode.CODE_SEND_TOO_FREQUENT, ex.getErrorCode());
    }

    // ---------- deregister ----------

    @Test
    void deregister_success() {
        DeregisterReq req = new DeregisterReq();
        req.setCode("123456");
        when(stringValueOps.get(RedisKeys.deregisterCode(10001L))).thenReturn("123456");
        when(userMapper.logicDelete(eq(10001L), any(LocalDateTime.class))).thenReturn(1);

        userService.deregister(10001L, req);

        verify(tokenService).invalidate(10001L);
        verify(redisTemplate).delete(RedisKeys.userInfo(10001L));
        verify(stringRedisTemplate).delete(RedisKeys.deregisterCode(10001L));
    }

    @Test
    void deregister_codeMismatch() {
        DeregisterReq req = new DeregisterReq();
        req.setCode("123456");
        when(stringValueOps.get(RedisKeys.deregisterCode(10001L))).thenReturn("000000");

        BizException ex = assertThrows(BizException.class, () -> userService.deregister(10001L, req));
        assertEquals(ErrorCode.CODE_INVALID_OR_EXPIRED, ex.getErrorCode());
        verify(userMapper, never()).logicDelete(anyLong(), any());
    }

    @Test
    void deregister_userNotFound() {
        DeregisterReq req = new DeregisterReq();
        req.setCode("123456");
        when(stringValueOps.get(RedisKeys.deregisterCode(10001L))).thenReturn("123456");
        when(userMapper.logicDelete(eq(10001L), any(LocalDateTime.class))).thenReturn(0);

        BizException ex = assertThrows(BizException.class, () -> userService.deregister(10001L, req));
        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
        verify(tokenService, never()).invalidate(anyLong());
    }

    // ---------- getUserInfo ----------

    @Test
    void getUserInfo_cacheHit() {
        UserInfoResp cached = new UserInfoResp();
        cached.setUserId(10001L);
        when(objectValueOps.get(RedisKeys.userInfo(10001L))).thenReturn(cached);

        UserInfoResp resp = userService.getUserInfo(10001L);

        assertSame(cached, resp);
        verify(userMapper, never()).selectById(anyLong());
    }

    @Test
    void getUserInfo_cacheMiss_backfill() {
        when(objectValueOps.get(RedisKeys.userInfo(10001L))).thenReturn(null);
        User user = buildUser();
        user.setCreateTime(LocalDateTime.now());
        when(userMapper.selectById(10001L)).thenReturn(user);

        UserInfoResp resp = userService.getUserInfo(10001L);

        assertEquals(10001L, resp.getUserId());
        assertEquals("iris", resp.getUsername());
        assertNull(ReflectionTestUtils.getField(resp, "avatar"));
        verify(objectValueOps).set(eq(RedisKeys.userInfo(10001L)), any(UserInfoResp.class),
                eq(30L), eq(TimeUnit.MINUTES));
    }

    @Test
    void getUserInfo_notFound() {
        when(objectValueOps.get(RedisKeys.userInfo(10001L))).thenReturn(null);
        when(userMapper.selectById(10001L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> userService.getUserInfo(10001L));
        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
        verify(objectValueOps, never()).set(anyString(), any(), anyLong(), any());
    }
}
