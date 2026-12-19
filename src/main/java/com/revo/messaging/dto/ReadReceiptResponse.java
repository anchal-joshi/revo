package com.revo.messaging.dto;

import java.util.UUID;

public record ReadReceiptResponse(UUID conversationId, int markedAsRead) {
}