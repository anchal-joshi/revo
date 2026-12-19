package com.revo.purchase.controller;

import com.revo.common.api.ApiResponse;
import com.revo.common.api.PageResponse;
import com.revo.purchase.dto.ApplicantListResponse;
import com.revo.purchase.dto.ApplicantSortBy;
import com.revo.purchase.dto.CreatePurchaseRequest;
import com.revo.purchase.dto.PurchaseRequestResponse;
import com.revo.purchase.entity.PurchaseRequestStatus;
import com.revo.purchase.service.PurchaseRequestQueryService;
import com.revo.purchase.service.PurchaseRequestService;
import com.revo.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class PurchaseRequestController {

    private final PurchaseRequestService requestService;
    private final PurchaseRequestQueryService queryService;

    public PurchaseRequestController(PurchaseRequestService requestService,
                                     PurchaseRequestQueryService queryService) {
        this.requestService = requestService;
        this.queryService = queryService;
    }

    @PostMapping("/products/{productId}/purchase-requests")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId,
            @RequestBody(required = false) CreatePurchaseRequest request) {
        var choice = (request == null) ? null : request.deliveryChoice();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Purchase request sent", requestService.create(principal.id(), productId, choice)));
    }

    @GetMapping("/purchase-requests/me")
    public ResponseEntity<ApiResponse<PageResponse<PurchaseRequestResponse>>> myRequests(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) PurchaseRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Your requests retrieved",
                queryService.myRequests(principal.id(), status, page, size)));
    }

    @GetMapping("/purchase-requests/received")
    public ResponseEntity<ApiResponse<PageResponse<PurchaseRequestResponse>>> receivedRequests(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @RequestParam(required = false) PurchaseRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Received requests retrieved",
                queryService.receivedRequests(principal.id(), status, page, size)));
    }

    @GetMapping("/purchase-requests/{requestId}")
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> get(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID requestId) {
        return ResponseEntity.ok(ApiResponse.success("Purchase request retrieved",
                queryService.get(principal.id(), requestId)));
    }

    @GetMapping("/products/{productId}/applicants")
    public ResponseEntity<ApiResponse<ApplicantListResponse>> applicants(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) ApplicantSortBy sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Applicants retrieved",
                queryService.applicants(principal.id(), productId, district, sortBy, page, size)));
    }
}