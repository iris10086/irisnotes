package mom.yhh.irisnotes.util;

/**
 * Redis Key 统一规划。见 doc/database-design.md 3.1。
 */
public final class RedisKeys {

    private RedisKeys() {
    }

    /** 单点登录 JWT：sso:token:{userId} */
    public static String ssoToken(Long userId) {
        return "sso:token:" + userId;
    }

    /** 注册邮箱验证码：email:code:register:{email} */
    public static String registerCode(String email) {
        return "email:code:register:" + email;
    }

    /** 注销邮箱验证码：email:code:deregister:{userId} */
    public static String deregisterCode(Long userId) {
        return "email:code:deregister:" + userId;
    }

    /** 验证码发送频率限制：email:limit:{email} */
    public static String emailLimit(String email) {
        return "email:limit:" + email;
    }

    /** 用户信息缓存：user:info:{userId} */
    public static String userInfo(Long userId) {
        return "user:info:" + userId;
    }

    /** 博客详情缓存：blog:detail:{blogId} */
    public static String blogDetail(Long blogId) {
        return "blog:detail:" + blogId;
    }
}
