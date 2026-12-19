package com.revo.purchase.controller;

import com.revo.common.api.ApiResponse;
import com.revo.purchase.dto.MarkProductSoldRequest;
import com.revo.purchase.dto.PurchaseRequestResponse;
import com.revo.purchase.service.SaleService;
import com.revo.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products/{productId}/mark-sold")
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PurchaseRequestResponse>> markSold(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId,
            @Valid @RequestBody MarkProductSoldRequest body) {
        return ResponseEntity.ok(ApiResponse.success("Product marked as sold",
                saleService.markSold(principal.id(), productId, body.purchaseRequestId())));
    }
}