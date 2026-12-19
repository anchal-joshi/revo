package com.revo.product.dto;

import com.revo.product.entity.DeliveryOption;
import com.revo.product.entity.ProductCondition;
import com.revo.product.entity.ProductStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String title,
        String description,
        BigDecimal price,
        String currency,
        ProductCondition condition,
        CategorySummary category,
        List<ProductImageResponse> images,
        String district,
        String municipality,
        DeliveryOption deliveryOption,
        ProductStatus status,
        SellerSummary seller,
        Instant createdAt
) {

    public record CategorySummary(UUID id, String name) {
    }

    public record SellerSummary(UUID id, String fullName, String profileImageUrl,
                                String district, String phone) {
    }
}