package com.revo.review.dto;

import java.time.Instant;
import java.util.UUID;

public record ReviewResponse(
        UUID id,
        ProductSummary product,
        UserSummary reviewer,
        UserSummary reviewee,
        int rating,
        String comment,
        Instant createdAt
) {

    public record ProductSummary(UUID id, String title) {
    }

    public record UserSummary(UUID id, String fullName, String profileImageUrl) {
    }
}