package com.revo.purchase.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

public record ConfirmActionRequest(
        @NotNull @AssertTrue(message = "must be true") Boolean confirmation
) {
}