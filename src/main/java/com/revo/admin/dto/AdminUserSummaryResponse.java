package com.revo.admin.dto;

import com.revo.user.entity.UserRole;
import com.revo.user.entity.UserStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminUserSummaryResponse(
        UUID id,
        String fullName,
        String email,
        String phone,
        String district,
        String municipality,
        UserRole role,
        UserStatus status,
        boolean emailVerified,
        Instant createdAt
) {
}