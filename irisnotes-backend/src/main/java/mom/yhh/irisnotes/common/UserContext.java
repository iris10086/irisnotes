package mom.yhh.irisnotes.common;

/**
 * 当前登录用户上下文，基于 ThreadLocal。
 * 由 AuthInterceptor 在校验通过后写入 userId，请求结束后清理。
 */
public final class UserContext {

    private static final ThreadLocal<Long> CURRENT_USER_ID = new ThreadLocal<>();

    private UserContext() {
    }

    public static void setUserId(Long userId) {
        CURRENT_USER_ID.set(userId);
    }

    public static Long getUserId() {
        return CURRENT_USER_ID.get();
    }

    public static void clear() {
        CURRENT_USER_ID.remove();
    }
}
