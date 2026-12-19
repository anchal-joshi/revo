package com.revo.messaging.controller;

import com.revo.common.api.ApiResponse;
import com.revo.common.exception.ApiException;
import com.revo.common.exception.BadRequestException;
import com.revo.messaging.dto.ReadPayload;
import com.revo.messaging.dto.SendMessagePayload;
import com.revo.messaging.service.ChatService;
import com.revo.messaging.service.ChatService.ReadResult;
import com.revo.messaging.service.ChatService.SentMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;

@Controller
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private static final String MESSAGES_QUEUE = "/queue/messages";
    private static final String READ_RECEIPTS_QUEUE = "/queue/read-receipts";

    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatController(ChatService chatService, SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/chat.send")
    public void send(@Payload SendMessagePayload payload, Principal principal) {
        if (payload == null || payload.conversationId() == null) {
            throw new BadRequestException("conversationId is required");
        }
        UUID senderId = UUID.fromString(principal.getName());

        // The service saves and commits before it returns, so we only push persisted messages
        SentMessage sent = chatService.send(senderId, payload.conversationId(), payload.content());

        messagingTemplate.convertAndSendToUser(principal.getName(), MESSAGES_QUEUE, sent.message());
        messagingTemplate.convertAndSendToUser(sent.recipientId().toString(), MESSAGES_QUEUE, sent.message());
    }

    @MessageMapping("/chat.read")
    public void read(@Payload ReadPayload payload, Principal principal) {
        if (payload == null || payload.conversationId() == null) {
            throw new BadRequestException("conversationId is required");
        }
        UUID userId = UUID.fromString(principal.getName());

        ReadResult result = chatService.markRead(userId, payload.conversationId());
        if (result.receipt().markedAsRead() > 0) {
            messagingTemplate.convertAndSendToUser(
                    result.recipientId().toString(), READ_RECEIPTS_QUEUE, result.receipt());
        }
    }

    @MessageExceptionHandler(ApiException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ApiResponse<Void> handleApiException(ApiException ex) {
        return ApiResponse.error(ex.getMessage());
    }

    @MessageExceptionHandler(Exception.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ApiResponse<Void> handleUnexpected(Exception ex) {
        log.warn("Chat message failed", ex);
        return ApiResponse.error("An unexpected error occurred");
    }
}