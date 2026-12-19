package com.revo.messaging.controller;

import com.revo.common.api.ApiResponse;
import com.revo.common.api.PageResponse;
import com.revo.messaging.dto.ConversationResponse;
import com.revo.messaging.dto.MessageResponse;
import com.revo.messaging.dto.ReadReceiptResponse;
import com.revo.messaging.service.ConversationService;
import com.revo.security.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ConversationResponse>>> list(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Conversations retrieved",
                conversationService.list(principal.id(), page, size)));
    }

    @GetMapping("/{conversationId}")
    public ResponseEntity<ApiResponse<ConversationResponse>> get(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID conversationId) {
        return ResponseEntity.ok(ApiResponse.success("Conversation retrieved",
                conversationService.get(principal.id(), conversationId)));
    }

    @GetMapping("/{conversationId}/messages")
    public ResponseEntity<ApiResponse<PageResponse<MessageResponse>>> messages(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(ApiResponse.success("Messages retrieved",
                conversationService.messages(principal.id(), conversationId, page, size)));
    }

    @PatchMapping("/{conversationId}/read")
    public ResponseEntity<ApiResponse<ReadReceiptResponse>> markRead(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID conversationId) {
        return ResponseEntity.ok(ApiResponse.success("Messages marked as read",
                conversationService.markRead(principal.id(), conversationId)));
    }
}