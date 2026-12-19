package com.revo.messaging.dto;

import com.revo.messaging.entity.ConversationStatus;
import com.revo.product.entity.ProductStatus;

import java.time.Instant;
import java.util.UUID;

public record ConversationResponse(
        UUID id,
        UUID purchaseRequestId,
        ProductSummary product,
        ParticipantSummary otherParticipant,
        ConversationStatus status,
        Instant createdAt,
        MessageResponse lastMessage,
        long unreadCount
) {

    public record ProductSummary(UUID id, String title, String imageUrl, ProductStatus status) {
    }

    public record ParticipantSummary(UUID id, String fullName, String profileImageUrl) {
    }
}