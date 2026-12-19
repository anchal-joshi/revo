package com.revo.purchase.dto;

import com.revo.purchase.entity.DeliveryChoice;
import com.revo.purchase.entity.PurchaseRequestStatus;

import java.time.Instant;
import java.util.UUID;

public record ApplicantResponse(
        UUID requestId,
        UUID buyerId,
        String fullName,
        String profileImageUrl,
        String district,
        String municipality,
        String phone,
        DeliveryChoice deliveryChoice,
        PurchaseRequestStatus status,
        boolean sameDistrict,
        Instant createdAt
) {
}