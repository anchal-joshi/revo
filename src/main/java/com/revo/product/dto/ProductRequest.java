package com.revo.product.dto;

import com.revo.product.entity.DeliveryOption;
import com.revo.product.entity.ProductCondition;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductRequest(

        @NotBlank @Size(max = 160)
        String title,

        @NotBlank @Size(max = 5000)
        String description,

        @NotNull
        UUID categoryId,

        @NotNull @DecimalMin(value = "0.00", message = "must be greater than or equal to 0")
        @Digits(integer = 10, fraction = 2, message = "must have at most 10 digits and 2 decimal places")
        BigDecimal price,

        @NotNull
        ProductCondition condition,

        @NotBlank @Size(max = 100)
        String district,

        @NotBlank @Size(max = 120)
        String municipality,

        @NotNull
        DeliveryOption deliveryOption
) {
}