package com.revo.admin.controller;

import com.revo.admin.dto.AdminProductResponse;
import com.revo.admin.service.AdminProductService;
import com.revo.common.api.ApiResponse;
import com.revo.common.api.PageResponse;
import com.revo.product.entity.ProductStatus;
import com.revo.purchase.dto.ReasonRequest;
import com.revo.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/products")
@PreAuthorize("hasRole('ADMIN')")
public class AdminProductController {

    private final AdminProductService productService;

    public AdminProductController(AdminProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdminProductResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID sellerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Listings retrieved",
                productService.list(keyword, status, categoryId, sellerId, page, size)));
    }

    @PatchMapping("/{productId}/remove")
    public ResponseEntity<ApiResponse<AdminProductResponse>> remove(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @PathVariable UUID productId,
            @Valid @RequestBody(required = false) ReasonRequest body) {
        String reason = (body == null) ? null : body.reason();
        return ResponseEntity.ok(ApiResponse.success("Listing removed",
                productService.remove(principal.id(), productId, reason)));
    }
}