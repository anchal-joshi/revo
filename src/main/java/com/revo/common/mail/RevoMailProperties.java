package com.revo.common.mail;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Locale;

@Validated
@ConfigurationProperties(prefix = "revo.mail")
public record RevoMailProperties(
        boolean enabled,
        @NotBlank String from,
        @NotBlank String verificationUrl,
        String provider,
        String brevoApiKey
) {

    public RevoMailProperties {
        provider = (provider == null || provider.isBlank()) ? "smtp" : provider.trim().toLowerCase(Locale.ROOT);
    }

    public boolean usesBrevo() {
        return "brevo".equals(provider);
    }
}