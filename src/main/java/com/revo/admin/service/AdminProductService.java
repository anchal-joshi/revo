package com.revo.admin.service;

import com.revo.admin.dto.AdminProductResponse;
import com.revo.admin.repository.AdminProductSpecifications;
import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.service.NotificationService;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.purchase.service.ListingRequestCloser;
import com.revo.report.repository.ReportRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AdminProductService {

    private static final Logger log = LoggerFactory.getLogger(AdminProductService.class);

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_KEYWORD_LENGTH = 100;

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));

    private final ProductRepository productRepository;
    private final ReportRepository reportRepository;
    private final ListingRequestCloser requestCloser;
    private final NotificationService notificationService;

    public AdminProductService(ProductRepository productRepository,
                               ReportRepository reportRepository,
                               ListingRequestCloser requestCloser,
                               NotificationService notificationService) {
        this.productRepository = productRepository;
        this.reportRepository = reportRepository;
        this.requestCloser = requestCloser;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminProductResponse> list(String keyword, ProductStatus status,
                                                   UUID categoryId, UUID sellerId, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (keyword != null && keyword.length() > MAX_KEYWORD_LENGTH) {
            throw new BadRequestException("keyword must be at most " + MAX_KEYWORD_LENGTH + " characters");
        }

        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        Page<Product> result = productRepository.findAll(
                AdminProductSpecifications.matching(keyword, status, categoryId, sellerId), pageable);

        // Pending report counts for the whole page, in one query
        List<UUID> ids = result.getContent().stream().map(Product::getId).toList();
        Map<UUID, Long> pending = pendingCounts(ids);

        return PageResponse.from(result, p -> toResponse(p, pending.getOrDefault(p.getId(), 0L)));
    }

    @Transactional
    public AdminProductResponse remove(UUID adminId, UUID productId, String reason) {
        // Same row lock as select, request, mark-sold, chat sending and the owner's removal
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (product.getStatus() == ProductStatus.SOLD) {
            throw new ConflictException("A sold listing is part of a completed sale and cannot be removed");
        }
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ConflictException("This listing has already been removed");
        }

        product.markRemoved();
        requestCloser.closeOpenRequests(product);

        String suffix = (reason == null || reason.isBlank()) ? "" : " Reason: " + reason.trim();
        notificationService.create(
                product.getSeller(),
                NotificationType.LISTING_REMOVED,
                "Your listing \"" + product.getTitle() + "\" was removed by a moderator." + suffix,
                product,
                null);

        log.info("Admin {} removed product {}", adminId, productId);
        return toResponse(product, pendingCounts(List.of(productId)).getOrDefault(productId, 0L));
    }

    // ---------- Helpers ----------

    private Map<UUID, Long> pendingCounts(List<UUID> productIds) {
        Map<UUID, Long> counts = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (Object[] row : reportRepository.countPendingByProductIds(productIds)) {
                counts.put((UUID) row[0], (Long) row[1]);
            }
        }
        return counts;
    }

    private static AdminProductResponse toResponse(Product p, long pendingReports) {
        return new AdminProductResponse(
                p.getId(),
                p.getTitle(),
                p.getPrice(),
                p.getStatus(),
                new AdminProductResponse.CategorySummary(p.getCategory().getId(), p.getCategory().getName()),
                new AdminProductResponse.SellerSummary(p.getSeller().getId(), p.getSeller().getFullName()),
                p.getDistrict(),
                p.getMunicipality(),
                pendingReports,
                p.getCreatedAt(),
                p.getSoldAt(),
                p.getRemovedAt());
    }
}