package com.revo.common.storage;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "revo.images")
public record ImageProperties(
        @Positive long maxFileSizeBytes,
        @Positive int maxImagesPerProduct,
        @NotEmpty List<String> allowedContentTypes
) {
}