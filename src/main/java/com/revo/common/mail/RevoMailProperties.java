package com.revo.common.mail;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "revo.mail")
public record RevoMailProperties(
        boolean enabled,
        @NotBlank String from,
        @NotBlank String verificationUrl
) {
}