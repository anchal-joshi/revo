package com.revo.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "revo.auth")
public record AuthProperties(
        @Positive long emailVerificationExpirationHours,
        @Positive int resendMaxPerEmail,
        @Positive int resendMaxPerIp,
        @Positive long resendWindowMinutes,
        @Positive long refreshTokenExpirationDays,
        @NotBlank String refreshCookieName,
        boolean refreshCookieSecure,
        @NotBlank String refreshCookieSameSite,
        @Positive int loginMaxFailuresPerEmailIp,
        @Positive int loginMaxFailuresPerIp,
        @Positive long loginWindowMinutes
) {
}