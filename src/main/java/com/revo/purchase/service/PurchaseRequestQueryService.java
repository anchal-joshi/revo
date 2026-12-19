package com.revo.purchase.service;

import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.purchase.dto.ApplicantListResponse;
import com.revo.purchase.dto.ApplicantResponse;
import com.revo.purchase.dto.ApplicantSortBy;
import com.revo.purchase.dto.PurchaseRequestResponse;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.purchase.entity.PurchaseRequestStatus;
import com.revo.purchase.repository.PurchaseRequestRepository;
import com.revo.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class PurchaseRequestQueryService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_DISTRICT_LENGTH = 100;

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));

    private final PurchaseRequestRepository requestRepository;
    private final ProductRepository productRepository;
    private final PurchaseRequestMapper mapper;

    public PurchaseRequestQueryService(PurchaseRequestRepository requestRepository,
                                       ProductRepository productRepository,
                                       PurchaseRequestMapper mapper) {
        this.requestRepository = requestRepository;
        this.productRepository = productRepository;
        this.mapper = mapper;
    }

    /** Requests the caller submitted. status is optional; null means all. */
    @Transactional(readOnly = true)
    public PageResponse<PurchaseRequestResponse> myRequests(UUID buyerId, PurchaseRequestStatus status,
                                                            int page, int size) {
        validatePaging(page, size);
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        Page<PurchaseRequest> result = (status == null)
                ? requestRepository.findByBuyer_Id(buyerId, pageable)
                : requestRepository.findByBuyer_IdAndStatus(buyerId, status, pageable);
        return mapper.toPage(result);
    }

    /** Requests on the caller's own listings. status is optional; null means all. */
    @Transactional(readOnly = true)
    public PageResponse<PurchaseRequestResponse> receivedRequests(UUID sellerId, PurchaseRequestStatus status,
                                                                  int page, int size) {
        validatePaging(page, size);
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        Page<PurchaseRequest> result = (status == null)
                ? requestRepository.findByProduct_Seller_Id(sellerId, pageable)
                : requestRepository.findByProduct_Seller_IdAndStatus(sellerId, status, pageable);
        return mapper.toPage(result);
    }

    /** Only the buyer and the listing owner may open a request. Everyone else sees a 404. */
    @Transactional(readOnly = true)
    public PurchaseRequestResponse get(UUID userId, UUID requestId) {
        PurchaseRequest request = requestRepository.findWithDetailsById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase request not found"));

        boolean isBuyer = request.getBuyer().getId().equals(userId);
        boolean isOwner = request.getProduct().isOwnedBy(userId);
        if (!isBuyer && !isOwner) {
            throw new ResourceNotFoundException("Purchase request not found");
        }
        return mapper.toResponse(request);
    }

    /** The seller's ranked list of everyone who asked to buy this listing. */
    @Transactional(readOnly = true)
    public ApplicantListResponse applicants(UUID ownerId, UUID productId, String district,
                                            ApplicantSortBy sortBy, int page, int size) {
        validatePaging(page, size);
        if (district != null && district.length() > MAX_DISTRICT_LENGTH) {
            throw new BadRequestException("district must be at most " + MAX_DISTRICT_LENGTH + " characters");
        }

        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (!product.isOwnedBy(ownerId)) {
            if (product.getStatus() == ProductStatus.REMOVED) {
                throw new ResourceNotFoundException("Product not found");
            }
            throw new ForbiddenException("Only the listing owner can view applicants");
        }

        // An empty string means "no district filter" (see the repository queries)
        String districtFilter = (district == null || district.isBlank())
                ? ""
                : district.trim().toLowerCase(Locale.ROOT);
        String productDistrict = product.getDistrict().trim().toLowerCase(Locale.ROOT);

        Pageable pageable = PageRequest.of(page, size);
        Page<PurchaseRequest> result = (sortBy == ApplicantSortBy.NEWEST)
                ? requestRepository.findApplicantsNewest(productId, districtFilter, pageable)
                : requestRepository.findApplicantsLocationFirst(productId, districtFilter, productDistrict, pageable);

        PageResponse<ApplicantResponse> applicants = PageResponse.from(result,
                r -> toApplicant(r, product.getDistrict()));
        return new ApplicantListResponse(productId, result.getTotalElements(), applicants);
    }

    // ---------- Helpers ----------

    private static ApplicantResponse toApplicant(PurchaseRequest r, String productDistrict) {
        User b = r.getBuyer();
        return new ApplicantResponse(
                r.getId(),
                b.getId(),
                b.getFullName(),
                b.getProfileImageUrl(),
                b.getDistrict(),
                b.getMunicipality(),
                b.getPhone(),
                r.getDeliveryChoice(),
                r.getStatus(),
                b.getDistrict().trim().equalsIgnoreCase(productDistrict.trim()),
                r.getCreatedAt());
    }

    private static void validatePaging(int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }
}