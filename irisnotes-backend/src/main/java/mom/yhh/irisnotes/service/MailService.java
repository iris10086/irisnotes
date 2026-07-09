package mom.yhh.irisnotes.service;

/**
 * 邮件服务：发送验证码邮件（异步）。
 */
public interface MailService {

    /**
     * 异步发送验证码邮件。
     *
     * @param to    收件邮箱
     * @param code  验证码
     * @param scene 场景描述（如「注册」「注销」），用于邮件正文
     */
    void sendCode(String to, String code, String scene);
}
