package com.revo.user.dto;

import com.revo.user.entity.UserRole;
import com.revo.user.entity.UserStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MyProfileResponse(
        UUID id,
        String fullName,
        String email,
        boolean emailVerified,
        UserRole role,
        UserStatus accountStatus,
        String profileImageUrl,
        String bio,
        String phone,
        String district,
        String municipality,
        Instant memberSince,
        List<InterestCategoryResponse> interests,
        List<String> customInterests,
        long activeListingsCount,
        long soldListingsCount,
        Double averageRating,
        long totalReviews
) {
}