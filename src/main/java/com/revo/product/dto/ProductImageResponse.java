package com.revo.product.dto;

import java.util.UUID;

public record ProductImageResponse(UUID id, String imageUrl, int displayOrder) {
}