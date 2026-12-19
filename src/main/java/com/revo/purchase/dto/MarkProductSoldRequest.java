package com.revo.purchase.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record MarkProductSoldRequest(
        @NotNull UUID purchaseRequestId,
        @NotNull @AssertTrue(message = "must be true") Boolean confirmation
) {
}