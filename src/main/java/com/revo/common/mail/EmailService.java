package com.revo.common.mail;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.HtmlUtils;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private static final String SUBJECT = "Verify your Revo email";
    private static final String BREVO_URL = "https://api.brevo.com/v3/smtp/email";

    private final JavaMailSender mailSender;
    private final RevoMailProperties properties;
    private final RestClient brevoClient;

    public EmailService(JavaMailSender mailSender, RevoMailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.brevoClient = RestClient.builder().requestFactory(factory).build();
    }

    /** Runs on a background thread. Never throws: a mail failure must not break the caller. */
    @Async
    public void sendVerificationEmail(String toEmail, String fullName, String rawToken, long validForHours) {
        String link = properties.verificationUrl() + "?token=" + rawToken;

        if (!properties.enabled()) {
            log.info("Mail disabled. Verification link for {}: {}", toEmail, link);
            return;
        }

        try {
            if (properties.usesBrevo()) {
                sendViaBrevo(toEmail, fullName, link, validForHours);
            } else {
                sendViaSmtp(toEmail, fullName, link, validForHours);
            }
        } catch (RestClientResponseException ex) {
            log.error("Brevo rejected the email to {}: {} {}", toEmail, ex.getStatusCode(),
                    ex.getResponseBodyAsString());
        } catch (Exception ex) {
            log.error("Failed to send verification email to {}", toEmail, ex);
        }
    }

    private void sendViaSmtp(String toEmail, String fullName, String link, long hours) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(properties.from());
        helper.setTo(toEmail);
        helper.setSubject(SUBJECT);
        helper.setText(plainText(fullName, link, hours), html(fullName, link, hours));
        mailSender.send(message);
    }

    private void sendViaBrevo(String toEmail, String fullName, String link, long hours) {
        String apiKey = properties.brevoApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("MAIL_PROVIDER is brevo but BREVO_API_KEY is not set");
        }
        Map<String, Object> payload = Map.of(
                "sender", Map.of("name", "Revo", "email", properties.from()),
                "to", List.of(Map.of("email", toEmail, "name", fullName)),
                "subject", SUBJECT,
                "htmlContent", html(fullName, link, hours),
                "textContent", plainText(fullName, link, hours));

        brevoClient.post()
                .uri(BREVO_URL)
                .header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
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