package com.revo.notification.dto;

import com.revo.notification.entity.NotificationType;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        NotificationType type,
        String message,
        UUID relatedProductId,
        UUID relatedRequestId,
        boolean isRead,
        Instant createdAt,
        Instant readAt
) {
}