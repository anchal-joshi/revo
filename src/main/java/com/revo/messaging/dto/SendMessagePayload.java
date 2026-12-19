package com.revo.messaging.dto;

import java.util.UUID;

public record SendMessagePayload(UUID conversationId, String content) {
}