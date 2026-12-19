package com.revo.admin.dto;

import com.revo.product.entity.ProductStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminProductResponse(
        UUID id,
        String title,
        BigDecimal price,
        ProductStatus status,
        CategorySummary category,
        SellerSummary seller,
        String district,
        String municipality,
        long pendingReports,
        Instant createdAt,
        Instant soldAt,
        Instant removedAt
) {

    public record CategorySummary(UUID id, String name) {
    }

    public record SellerSummary(UUID id, String fullName) {
    }
}