package com.revo.user.dto;

import com.revo.user.entity.UserStatus;

import java.time.Instant;

public record AccountDeletionResponse(UserStatus state, Instant deletedAt) {
}