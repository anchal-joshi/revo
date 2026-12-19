package com.revo.report.dto;

import com.revo.product.entity.ProductStatus;
import com.revo.report.entity.ReportReason;
import com.revo.report.entity.ReportStatus;

import java.time.Instant;
import java.util.UUID;

public record ReportResponse(
        UUID id,
        ReportReason reason,
        String description,
        ReportStatus status,
        ProductSummary product,
        UserSummary reporter,
        UserSummary reviewedBy,
        Instant reviewedAt,
        String adminNote,
        Instant createdAt,
        Instant updatedAt
) {

    public record ProductSummary(UUID id, String title, ProductStatus status,
                                 UUID sellerId, String sellerName) {
    }

    public record UserSummary(UUID id, String fullName) {
    }
}