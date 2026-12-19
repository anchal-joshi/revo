package com.revo.purchase.dto;

import com.revo.product.entity.ProductStatus;
import com.revo.purchase.entity.DeliveryChoice;
import com.revo.purchase.entity.PurchaseRequestStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PurchaseRequestResponse(
        UUID id,
        ProductSummary product,
        BuyerSummary buyer,
        DeliveryChoice deliveryChoice,
        PurchaseRequestStatus status,
        Instant createdAt,
        Instant updatedAt
) {

    public record ProductSummary(UUID id, String title, BigDecimal price,
                                 String imageUrl, ProductStatus status) {
    }

    public record BuyerSummary(UUID id, String fullName, String profileImageUrl,
                               String district, String municipality, String phone) {
    }
}