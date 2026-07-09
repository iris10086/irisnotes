package mom.yhh.irisnotes.service;

/**
 * 令牌服务：JWT 签发/校验 + Redis SSO 单点。
 * 见 doc/user-module-design.md 1.2。
 */
public interface TokenService {

    /**
     * 签发 JWT 并写入 Redis sso:token:{userId}（TTL 与 JWT 一致）。
     * 重复登录覆盖旧 token，实现「后登录踢前者」。
     */
    String issue(Long userId, String username);

    /**
     * 校验 token：验签通过且与 Redis 中记录一致返回 userId，否则返回 null。
     */
    Long verify(String token);

    /**
     * 失效指定用户的令牌（删除 Redis sso:token:{userId}）。
     */
    void invalidate(Long userId);
}
