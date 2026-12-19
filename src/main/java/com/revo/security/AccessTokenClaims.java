package com.revo.security;

import com.revo.user.entity.UserRole;

import java.util.UUID;

public record AccessTokenClaims(UUID userId, UserRole role) {
}