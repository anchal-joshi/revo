package com.revo.common.mail;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final RevoMailProperties properties;

    public EmailService(JavaMailSender mailSender, RevoMailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    /**
     * Runs on a background thread so registration doesn't wait for the SMTP server.
     * Never throws: a mail failure must not break the caller.
     */
    @Async
    public void sendVerificationEmail(String toEmail, String fullName, String rawToken, long validForHours) {
        String link = properties.verificationUrl() + "?token=" + rawToken;

        if (!properties.enabled()) {
            // Development convenience only. This logs a secret, so keep MAIL_ENABLED=true in production.
            log.info("Mail disabled. Verification link for {}: {}", toEmail, link);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(properties.from());
            helper.setTo(toEmail);
            helper.setSubject("Verify your Revo email");
            helper.setText(plainText(fullName, link, validForHours), html(fullName, link, validForHours));
            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Failed to send verification email to {}", toEmail, ex);
        }
    }

    private String plainText(String fullName, String link, long hours) {
        return """
                Hi %s,

                Welcome to Revo! Please verify your email address by opening this link:

                %s

                The link expires in %d hours. If you didn't create a Revo account, you can ignore this email.
                """.formatted(fullName, link, hours);
    }

    private String html(String fullName, String link, long hours) {
        String safeName = HtmlUtils.htmlEscape(fullName);
        String safeLink = HtmlUtils.htmlEscape(link);
        return """
                <div style="font-family: Arial, sans-serif; max-width: 480px; margin: 0 auto; color: #222;">
                  <h2>Welcome to Revo, %s!</h2>
                  <p>Please verify your email address to start buying and selling.</p>
                  <p>
                    <a href="%s"
                       style="display: inline-block; padding: 12px 24px; background: #2563eb;
                              color: #ffffff; text-decoration: none; border-radius: 6px;">
                      Verify email
                    </a>
                  </p>
                  <p style="font-size: 13px; color: #555;">
                    Or copy this link into your browser:<br>%s
                  </p>
                  <p style="font-size: 13px; color: #555;">
                    This link expires in %d hours. If you didn't create a Revo account, you can ignore this email.
                  </p>
                </div>
                """.formatted(safeName, safeLink, safeLink, hours);
    }
}