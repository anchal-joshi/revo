package com.revo.category.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateCategoryStatusRequest(
        @NotNull Boolean isActive
) {
}