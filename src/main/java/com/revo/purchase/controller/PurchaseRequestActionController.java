package com.revo.purchase.controller;

import com.revo.common.api.ApiResponse;
import com.revo.purchase.dto.ConfirmActionRequest;
import com.revo.purchase.dto.PurchaseRequestResponse;
import com.revo.purchase.dto.ReasonRequest;
import com.revo.purchase.service.PurchaseRequestWorkflowService;
import com.revo.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/purchase-requests/{requestId}")
public class PurchaseRequestActionController {

    private final PurchaseRequestWorkflowService workflowService;

    public PurchaseRequestActionController(PurchaseRequestWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PatchMapping("/select")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> select(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID requestId,
            @Valid @RequestBody ConfirmActionRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Applicant selected",
                workflowService.select(principal.id(), requestId)));
    }

    @PatchMapping("/reject")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> reject(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID requestId,
            @Valid @RequestBody(required = false) ReasonRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Request rejected",
                workflowService.reject(principal.id(), requestId, reasonOf(body))));
    }

    @PatchMapping("/release")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> release(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID requestId,
            @Valid @RequestBody(required = false) ReasonRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Selection released",
                workflowService.release(principal.id(), requestId, reasonOf(body))));
    }

    @PatchMapping("/cancel")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> cancel(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID requestId,
            @Valid @RequestBody(required = false) ReasonRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Request cancelled",
                workflowService.cancel(principal.id(), requestId, reasonOf(body))));
    }

    private static String reasonOf(ReasonRequest body) {
        return body == null ? null : body.reason();
    }
}