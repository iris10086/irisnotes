package mom.yhh.irisnotes.service.impl;

import lombok.extern.slf4j.Slf4j;
import mom.yhh.irisnotes.service.MailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * MailService 实现：通过 Spring Mail 异步发送验证码。
 * 发件人配置见 application-email.yml。
 */
@Slf4j
@Service
public class MailServiceImpl implements MailService {

    private final JavaMailSender mailSender;
    private final String from;
    private final int expireMinutes;

    public MailServiceImpl(JavaMailSender mailSender,
                           @Value("${irisnotes.mail.from}") String from,
                           @Value("${irisnotes.mail.code-expire-minutes}") int expireMinutes) {
        this.mailSender = mailSender;
        this.from = from;
        this.expireMinutes = expireMinutes;
    }

    @Async
    @Override
    public void sendCode(String to, String code, String scene) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject("IrisNotes " + scene + "验证码");
            message.setText("您的" + scene + "验证码为：" + code
                    + "，有效期 " + expireMinutes + " 分钟，请勿泄露给他人。");
            mailSender.send(message);
            log.info("verification code mail sent to {}", to);
        } catch (Exception e) {
            log.error("send mail to {} failed", to, e);
        }
    }
}
