package com.revo.cart.dto;

import com.revo.product.entity.ProductStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CartResponse(List<CartItemResponse> items, int totalItems) {

    public record CartItemResponse(
            UUID id,
            UUID productId,
            String title,
            BigDecimal price,
            String imageUrl,
            ProductStatus productStatus,
            UUID sellerId,
            Instant addedAt
    ) {
    }
}