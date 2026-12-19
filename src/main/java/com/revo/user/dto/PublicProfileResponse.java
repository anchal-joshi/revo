package com.revo.user.dto;

import java.time.Instant;
import java.util.UUID;

public record PublicProfileResponse(
        UUID id,
        String fullName,
        String profileImageUrl,
        String bio,
        String phone,
        String district,
        String municipality,
        Instant memberSince,
        long activeListingsCount,
        long soldListingsCount,
        Double averageRating,
        long totalReviews
) {
}