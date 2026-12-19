package com.revo.purchase.service;

import com.revo.common.api.PageResponse;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductImage;
import com.revo.product.repository.ProductImageRepository;
import com.revo.purchase.dto.PurchaseRequestResponse;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class PurchaseRequestMapper {

    private final ProductImageRepository imageRepository;

    public PurchaseRequestMapper(ProductImageRepository imageRepository) {
        this.imageRepository = imageRepository;
    }

    /** Single request: one small extra query for the product's first image. */
    public PurchaseRequestResponse toResponse(PurchaseRequest r) {
        String imageUrl = imageRepository.findByProduct_IdOrderByDisplayOrderAsc(r.getProduct().getId())
                .stream()
                .findFirst()
                .map(ProductImage::getImageUrl)
                .orElse(null);
        return build(r, imageUrl);
    }

    /** A page of requests: the first image of every product comes from one query. */
    public PageResponse<PurchaseRequestResponse> toPage(Page<PurchaseRequest> page) {
        List<UUID> productIds = page.getContent().stream()
                .map(r -> r.getProduct().getId())
                .distinct()
                .toList();

        Map<UUID, String> firstImage = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (ProductImage image : imageRepository.findByProduct_IdInOrderByDisplayOrderAsc(productIds)) {
                firstImage.putIfAbsent(image.getProduct().getId(), image.getImageUrl());
            }
        }
        return PageResponse.from(page, r -> build(r, firstImage.get(r.getProduct().getId())));
    }

    private PurchaseRequestResponse build(PurchaseRequest r, String imageUrl) {
        Product p = r.getProduct();
        User b = r.getBuyer();
        return new PurchaseRequestResponse(
                r.getId(),
                new PurchaseRequestResponse.ProductSummary(
                        p.getId(), p.getTitle(), p.getPrice(), imageUrl, p.getStatus()),
                new PurchaseRequestResponse.BuyerSummary(
                        b.getId(), b.getFullName(), b.getProfileImageUrl(),
                        b.getDistrict(), b.getMunicipality(), b.getPhone()),
                r.getDeliveryChoice(),
                r.getStatus(),
                r.getCreatedAt(),
                r.getUpdatedAt());
    }
}