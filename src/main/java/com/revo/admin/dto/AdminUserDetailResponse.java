package com.revo.admin.dto;

import com.revo.user.entity.UserRole;
import com.revo.user.entity.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminUserDetailResponse(
        UUID id,
        String fullName,
        String email,
        String phone,
        String district,
        String municipality,
        String bio,
        String profileImageUrl,
        UserRole role,
        UserStatus status,
        boolean emailVerified,
        Instant createdAt,
        Instant deletionRequestedAt,
        String statusReason,
        Instant statusChangedAt,
        UUID statusChangedBy,
        long activeListingsCount,
        long soldListingsCount,
        long removedListingsCount
) {
}