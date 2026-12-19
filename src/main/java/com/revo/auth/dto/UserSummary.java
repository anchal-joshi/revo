package com.revo.auth.dto;

import com.revo.user.entity.UserRole;

import java.util.UUID;

public record UserSummary(UUID id, String fullName, String email, UserRole role, String profileImageUrl) {
}