package mom.yhh.irisnotes.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import mom.yhh.irisnotes.service.UserService;
import mom.yhh.irisnotes.util.EmailCodeUtil;
import mom.yhh.irisnotes.util.RedisKeys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * 用户服务实现。详细流程见 doc/user-module-design.md。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final int STATUS_NORMAL = 1;
    private static final int DELETED_NO = 0;
    private static final long USER_INFO_CACHE_MINUTES = 30;

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final MailService mailService;
    private final StringRedisTemplate stringRedisTemplate;
    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${irisnotes.mail.code-expire-minutes}")
    private long codeExpireMinutes;

    @Value("${irisnotes.mail.code-limit-seconds}")
    private long codeLimitSeconds;

    @Override
    public void sendRegisterCode(SendCodeReq req) {
        String email = req.getEmail();
        if (userMapper.countByEmail(email) > 0) {
            throw new BizException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        ensureNotTooFrequent(email);

        String code = EmailCodeUtil.generate();
        stringRedisTemplate.opsForValue().set(
                RedisKeys.registerCode(email), code, codeExpireMinutes, TimeUnit.MINUTES);
        markLimit(email);

        mailService.sendCode(email, code, "注册");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long register(RegisterReq req) {
        String codeKey = RedisKeys.registerCode(req.getEmail());
        String cached = stringRedisTemplate.opsForValue().get(codeKey);
        if (cached == null || !cached.equals(req.getCode())) {
            throw new BizException(ErrorCode.CODE_INVALID_OR_EXPIRED);
        }
        if (userMapper.countByUsername(req.getUsername()) > 0) {
            throw new BizException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }
        if (userMapper.countByEmail(req.getEmail()) > 0) {
            throw new BizException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setUsername(req.getUsername());
        user.setNickname(req.getNickname());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setEmail(req.getEmail());
        user.setStatus(STATUS_NORMAL);
        user.setCreateTime(now);
        user.setUpdateTime(now);
        user.setDeleted(DELETED_NO);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            log.warn("register duplicate key: {}", e.getMessage());
            throw new BizException(ErrorCode.USERNAME_ALREADY_EXISTS, "用户名或邮箱已存在");
        }

        stringRedisTemplate.delete(codeKey);
        return user.getId();
    }

    @Override
    public LoginResp login(LoginReq req, String loginIp) {
        User user = req.getAccount().contains("@")
                ? userMapper.selectByEmail(req.getAccount())
                : userMapper.selectByUsername(req.getAccount());
        if (user == null) {
            throw new BizException(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR);
        }
        if (user.getStatus() == null || user.getStatus() != STATUS_NORMAL) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }
        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.ACCOUNT_OR_PASSWORD_ERROR);
        }

        String token = tokenService.issue(user.getId(), user.getUsername());
        userMapper.updateLastLogin(user.getId(), LocalDateTime.now(), loginIp);

        return new LoginResp(token, user.getId(), user.getNickname());
    }

    @Override
    public void updateProfile(Long userId, UpdateProfileReq req) {
        boolean allBlank = !StringUtils.hasText(req.getNickname())
                && !StringUtils.hasText(req.getAvatar())
                && !StringUtils.hasText(req.getPassword());
        if (allBlank) {
            throw new BizException(ErrorCode.PARAM_INVALID);
        }

        User update = new User();
        update.setId(userId);
        update.setNickname(StringUtils.hasText(req.getNickname()) ? req.getNickname() : null);
        update.setAvatar(StringUtils.hasText(req.getAvatar()) ? req.getAvatar() : null);
        if (StringUtils.hasText(req.getPassword())) {
            update.setPassword(passwordEncoder.encode(req.getPassword()));
        }
        update.setUpdateTime(LocalDateTime.now());

        int rows = userMapper.updateSelective(update);
        if (rows == 0) {
            throw new BizException(ErrorCode.USER_NOT_FOUND);
        }
        redisTemplate.delete(RedisKeys.userInfo(userId));
    }

    @Override
    public void sendDeregisterCode(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND);
        }
        ensureNotTooFrequent(user.getEmail());

        String code = EmailCodeUtil.generate();
        stringRedisTemplate.opsForValue().set(
                RedisKeys.deregisterCode(userId), code, codeExpireMinutes, TimeUnit.MINUTES);
        markLimit(user.getEmail());

        mailService.sendCode(user.getEmail(), code, "注销");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deregister(Long userId, DeregisterReq req) {
        String codeKey = RedisKeys.deregisterCode(userId);
        String cached = stringRedisTemplate.opsForValue().get(codeKey);
        if (cached == null || !cached.equals(req.getCode())) {
            throw new BizException(ErrorCode.CODE_INVALID_OR_EXPIRED);
        }

        int rows = userMapper.logicDelete(userId, LocalDateTime.now());
        if (rows == 0) {
            throw new BizException(ErrorCode.USER_NOT_FOUND);
        }

        tokenService.invalidate(userId);
        redisTemplate.delete(RedisKeys.userInfo(userId));
        stringRedisTemplate.delete(codeKey);
    }

    @Override
    public UserInfoResp getUserInfo(Long userId) {
        String cacheKey = RedisKeys.userInfo(userId);
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached instanceof UserInfoResp resp) {
            return resp;
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND);
        }

        UserInfoResp resp = new UserInfoResp();
        resp.setUserId(user.getId());
        resp.setUsername(user.getUsername());
        resp.setNickname(user.getNickname());
        resp.setAvatar(user.getAvatar());
        resp.setCreateTime(user.getCreateTime());

        redisTemplate.opsForValue().set(cacheKey, resp, USER_INFO_CACHE_MINUTES, TimeUnit.MINUTES);
        return resp;
    }

    /**
     * 校验验证码发送频率，处于冷却中则拒绝。
     */
    private void ensureNotTooFrequent(String email) {
        Boolean limited = stringRedisTemplate.hasKey(RedisKeys.emailLimit(email));
        if (Boolean.TRUE.equals(limited)) {
            throw new BizException(ErrorCode.CODE_SEND_TOO_FREQUENT);
        }
    }

    /**
     * 设置发送频率限制标记。
     */
    private void markLimit(String email) {
        stringRedisTemplate.opsForValue().set(
                RedisKeys.emailLimit(email), "1", codeLimitSeconds, TimeUnit.SECONDS);
    }
}
