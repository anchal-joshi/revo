package com.revo.messaging.dto;

import com.revo.messaging.entity.Message;

import java.time.Instant;
import java.util.UUID;

public record MessageResponse(
        UUID id,
        UUID conversationId,
        SenderSummary sender,
        String content,
        Instant readAt,
        Instant createdAt
) {

    public record SenderSummary(UUID id, String fullName) {
    }

    public static MessageResponse from(Message m) {
        return new MessageResponse(
                m.getId(),
                m.getConversation().getId(),
                new SenderSummary(m.getSender().getId(), m.getSender().getFullName()),
                m.getContent(),
                m.getReadAt(),
                m.getCreatedAt());
    }
}