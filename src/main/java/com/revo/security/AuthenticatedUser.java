package com.revo.security;

import com.revo.user.entity.UserRole;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String email, UserRole role) {
}