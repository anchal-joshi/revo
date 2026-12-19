package com.revo.product.dto;

import com.revo.product.entity.DeliveryOption;
import com.revo.product.entity.ProductCondition;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductSearchCriteria(
        String keyword,
        UUID categoryId,
        String district,
        String municipality,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        ProductCondition condition,
        DeliveryOption deliveryOption,
        ProductSortBy sortBy
) {
}