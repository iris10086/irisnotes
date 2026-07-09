package mom.yhh.irisnotes.service;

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
import mom.yhh.irisnotes.util.RedisKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/**
 * 用户服务集成测试：使用真实 MyBatis Mapper(MySQL) + 真实 Redis + 真实 BCrypt 编码器，
 * 仅 mock MailService 以避免真实发送邮件。
 * DB 变更靠 @Transactional 回滚；Redis 键在 @AfterEach 手动清理。
 */
@SpringBootTest
@Transactional
class UserServiceIntegrationTest {

    @Autowired
    private UserService userService;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @MockBean
    private MailService mailService;
    @MockBean
    private BlogService blogService;

    private final Set<String> redisKeysToClean = new HashSet<>();

    @AfterEach
    void cleanupRedis() {
        if (!redisKeysToClean.isEmpty()) {
            stringRedisTemplate.delete(redisKeysToClean);
            redisKeysToClean.clear();
        }
    }

    private String uniqueEmail() {
        return "it_" + System.nanoTime() + "@example.com";
    }

    private String uniqueUsername() {
        return "it_user_" + (System.nanoTime() % 1_000_000_000L);
    }

    private User seedUser(String username, String email, String rawPassword) {
        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setUsername(username);
        user.setNickname("Iris");
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setEmail(email);
        user.setStatus(1);
        user.setCreateTime(now);
        user.setUpdateTime(now);
        user.setDeleted(0);
        userMapper.insert(user);
        assertNotNull(user.getId());
        return user;
    }

    // ---------- sendRegisterCode ----------

    @Test
    void sendRegisterCode_writesCodeAndLimitToRedis() {
        String email = uniqueEmail();
        SendCodeReq req = new SendCodeReq();
        req.setEmail(email);
        redisKeysToClean.add(RedisKeys.registerCode(email));
        redisKeysToClean.add(RedisKeys.emailLimit(email));

        userService.sendRegisterCode(req);

        String code = stringRedisTemplate.opsForValue().get(RedisKeys.registerCode(email));
        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(Boolean.TRUE.equals(stringRedisTemplate.hasKey(RedisKeys.emailLimit(email))));
        verify(mailService).sendCode(eq(email), anyString(), eq("注册"));
    }

    @Test
    void sendRegisterCode_rejectsWhenInCooldown() {
        String email = uniqueEmail();
        SendCodeReq req = new SendCodeReq();
        req.setEmail(email);
        redisKeysToClean.add(RedisKeys.registerCode(email));
        redisKeysToClean.add(RedisKeys.emailLimit(email));

        userService.sendRegisterCode(req);

        BizException ex = assertThrows(BizException.class, () -> userService.sendRegisterCode(req));
        assertEquals(ErrorCode.CODE_SEND_TOO_FREQUENT, ex.getErrorCode());
    }

    // ---------- register ----------

    @Test
    void register_persistsUserWithBcryptHash() {
        String email = uniqueEmail();
        String username = uniqueUsername();
        redisKeysToClean.add(RedisKeys.registerCode(email));
        redisKeysToClean.add(RedisKeys.emailLimit(email));

        stringRedisTemplate.opsForValue().set(RedisKeys.registerCode(email), "654321");

        RegisterReq req = new RegisterReq();
        req.setUsername(username);
        req.setNickname("Iris");
        req.setPassword("secret1");
        req.setEmail(email);
        req.setCode("654321");

        Long userId = userService.register(req);

        assertNotNull(userId);
        User saved = userMapper.selectById(userId);
        assertNotNull(saved);
        assertEquals(username, saved.getUsername());
        assertNotEqualsPlain(saved.getPassword());
        assertTrue(passwordEncoder.matches("secret1", saved.getPassword()));
        assertNull(stringRedisTemplate.opsForValue().get(RedisKeys.registerCode(email)));
    }

    private void assertNotEqualsPlain(String stored) {
        assertTrue(stored.startsWith("$2"), "password must be BCrypt hashed");
    }

    @Test
    void register_failsOnWrongCode() {
        String email = uniqueEmail();
        redisKeysToClean.add(RedisKeys.registerCode(email));
        stringRedisTemplate.opsForValue().set(RedisKeys.registerCode(email), "111111");

        RegisterReq req = new RegisterReq();
        req.setUsername(uniqueUsername());
        req.setNickname("Iris");
        req.setPassword("secret1");
        req.setEmail(email);
        req.setCode("999999");

        BizException ex = assertThrows(BizException.class, () -> userService.register(req));
        assertEquals(ErrorCode.CODE_INVALID_OR_EXPIRED, ex.getErrorCode());
    }

    @Test
    void register_failsOnDuplicateUsername() {
        String existingUsername = uniqueUsername();
        seedUser(existingUsername, uniqueEmail(), "secret1");

        String email = uniqueEmail();
        redisKeysToClean.add(RedisKeys.registerCode(email));
        stringRedisTemplate.opsForValue().set(RedisKeys.registerCode(email), "222222");

        RegisterReq req = new RegisterReq();
        req.setUsername(existingUsername);
        req.setNickname("Iris");
        req.setPassword("secret1");
        req.setEmail(email);
        req.setCode("222222");

        BizException ex = assertThrows(BizException.class, () -> userService.register(req));
        assertEquals(ErrorCode.USERNAME_ALREADY_EXISTS, ex.getErrorCode());
    }

    // ---------- login ----------

    @Test
    void login_success_issuesTokenAndUpdatesLastLogin() {
        String username = uniqueUsername();
        User user = seedUser(username, uniqueEmail(), "secret1");
        redisKeysToClean.add(RedisKeys.ssoToken(user.getId()));

        LoginReq req = new LoginReq();
        req.setAccount(username);
        req.setPassword("secret1");

        LoginResp resp = userService.login(req, "1.2.3.4");

        assertNotNull(resp.getToken());
        assertEquals(user.getId(), resp.getUserId());
        assertEquals(resp.getToken(), stringRedisTemplate.opsForValue().get(RedisKeys.ssoToken(user.getId())));

        User reloaded = userMapper.selectById(user.getId());
        assertEquals("1.2.3.4", reloaded.getLastLoginIp());
        assertNotNull(reloaded.getLastLoginTime());
    }

    @Test
    void login_byEmail_success() {
        String email = uniqueEmail();
        User user = seedUser(uniqueUsername(), email, "secret1");
        redisKeysToClean.add(RedisKeys.ssoToken(user.getId()));

        LoginReq req = new LoginReq();
        req.setAccount(email);
        req.setPassword("secret1");

        LoginResp resp = userService.login(req, "1.2.3.4");
        assertEquals(user.getId(), resp.getUserId());
    }

    @Test
    void login_wrongPassword_throws() {
        String username = uniqueUsername();
        seedUser(username, uniqueEmail(), "secret1");

        LoginReq req = new LoginReq();
        req.setAccount(username);
        req.setPassword("wrongpass");

        BizException ex = assertThrows(BizException.class, () -> userService.login(req, "1.2.3.4"));
        assertEquals(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR, ex.getErrorCode());
    }

    // ---------- updateProfile ----------

    @Test
    void updateProfile_updatesDbAndInvalidatesCache() {
        User user = seedUser(uniqueUsername(), uniqueEmail(), "secret1");
        redisKeysToClean.add(RedisKeys.userInfo(user.getId()));

        userService.getUserInfo(user.getId());
        assertNotNull(redisTemplate.opsForValue().get(RedisKeys.userInfo(user.getId())));

        UpdateProfileReq req = new UpdateProfileReq();
        req.setNickname("NewNick");
        req.setPassword("newsecret");

        userService.updateProfile(user.getId(), req);

        User reloaded = userMapper.selectById(user.getId());
        assertEquals("NewNick", reloaded.getNickname());
        assertTrue(passwordEncoder.matches("newsecret", reloaded.getPassword()));
        assertNull(redisTemplate.opsForValue().get(RedisKeys.userInfo(user.getId())));
    }

    // ---------- deregister ----------

    @Test
    void deregister_logicDeletesAndClearsToken() {
        User user = seedUser(uniqueUsername(), uniqueEmail(), "secret1");
        redisKeysToClean.add(RedisKeys.ssoToken(user.getId()));
        redisKeysToClean.add(RedisKeys.userInfo(user.getId()));
        redisKeysToClean.add(RedisKeys.deregisterCode(user.getId()));

        stringRedisTemplate.opsForValue().set(RedisKeys.ssoToken(user.getId()), "some-token");
        stringRedisTemplate.opsForValue().set(RedisKeys.deregisterCode(user.getId()), "333333");

        DeregisterReq req = new DeregisterReq();
        req.setCode("333333");

        userService.deregister(user.getId(), req);

        assertNull(userMapper.selectById(user.getId()));
        assertNull(stringRedisTemplate.opsForValue().get(RedisKeys.ssoToken(user.getId())));
        assertNull(stringRedisTemplate.opsForValue().get(RedisKeys.deregisterCode(user.getId())));
    }

    // ---------- getUserInfo ----------

    @Test
    void getUserInfo_backfillsCache() {
        User user = seedUser(uniqueUsername(), uniqueEmail(), "secret1");
        redisKeysToClean.add(RedisKeys.userInfo(user.getId()));

        UserInfoResp resp = userService.getUserInfo(user.getId());

        assertEquals(user.getId(), resp.getUserId());
        assertEquals(user.getUsername(), resp.getUsername());
        Object cached = redisTemplate.opsForValue().get(RedisKeys.userInfo(user.getId()));
        assertNotNull(cached);
        assertTrue(cached instanceof UserInfoResp);
    }

    @Test
    void getUserInfo_notFound() {
        BizException ex = assertThrows(BizException.class, () -> userService.getUserInfo(999_999_999L));
        assertEquals(ErrorCode.USER_NOT_FOUND, ex.getErrorCode());
    }
}
