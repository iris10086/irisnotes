package mom.yhh.irisnotes.util;

import java.security.SecureRandom;

/**
 * 邮箱验证码工具：生成 6 位数字验证码。
 */
public final class EmailCodeUtil {

    private static final SecureRandom RANDOM = new SecureRandom();

    private EmailCodeUtil() {
    }

    /**
     * 生成 6 位数字验证码（000000-999999，左补零）。
     */
    public static String generate() {
        int code = RANDOM.nextInt(1_000_000);
        return String.format("%06d", code);
    }
}
