package com.revo.product.service;

import com.revo.category.entity.Category;
import com.revo.category.repository.CategoryRepository;
import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.common.exception.UnauthorizedException;
import com.revo.product.dto.ProductImageResponse;
import com.revo.product.dto.ProductRequest;
import com.revo.product.dto.ProductResponse;
import com.revo.product.dto.ProductSearchCriteria;
import com.revo.product.dto.ProductSortBy;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductImageRepository;
import com.revo.product.repository.ProductRepository;
import com.revo.product.repository.ProductSpecifications;
import com.revo.security.AuthenticatedUser;
import com.revo.user.entity.User;
import com.revo.user.entity.UserRole;
import com.revo.user.repository.UserInterestRepository;
import com.revo.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revo.purchase.service.ListingRequestCloser;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private static final String CURRENCY = "NPR";
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_KEYWORD_LENGTH = 100;
    private final ListingRequestCloser requestCloser;

    /** Used when a user has no interests, so the IN (...) list is never empty. Matches nothing. */
    private static final UUID NO_CATEGORY = new UUID(0L, 0L);

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));

    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final UserInterestRepository userInterestRepository;

    public ProductService(ProductRepository productRepository,
                          ProductImageRepository imageRepository,
                          CategoryRepository categoryRepository,
                          UserRepository userRepository,
                          UserInterestRepository userInterestRepository,
                          ListingRequestCloser requestCloser) {
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.userInterestRepository = userInterestRepository;
        this.requestCloser = requestCloser;
    }

    // ---------- Create / view / update / remove ----------

    @Transactional
    public ProductResponse create(UUID sellerId, ProductRequest request) {
        User seller = userRepository.findById(sellerId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));
        Category category = categoryRepository.findByIdAndActiveTrue(request.categoryId())
                .orElseThrow(() -> new BadRequestException("Selected category is invalid"));

        Product product = productRepository.save(new Product(
                seller,
                category,
                request.title().trim(),
                request.description().trim(),
                request.price(),
                request.condition(),
                request.district().trim(),
                request.municipality().trim(),
                request.deliveryOption()));

        return toResponse(product, List.of());
    }

    /** viewer is null for anonymous visitors. */
    @Transactional(readOnly = true)
    public ProductResponse get(UUID productId, AuthenticatedUser viewer) {
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (product.getStatus() == ProductStatus.REMOVED && !canSeeRemoved(product, viewer)) {
            throw new ResourceNotFoundException("Product not found");
        }
        return toResponse(product, loadImages(productId));
    }

    @Transactional
    public ProductResponse update(UUID userId, UUID productId, ProductRequest request) {
        Product product = loadOwned(userId, productId);
        requireAvailable(product, "edited");

        Category category = product.getCategory();
        if (!category.getId().equals(request.categoryId())) {
            category = categoryRepository.findByIdAndActiveTrue(request.categoryId())
                    .orElseThrow(() -> new BadRequestException("Selected category is invalid"));
        }

        product.updateDetails(
                category,
                request.title().trim(),
                request.description().trim(),
                request.price(),
                request.condition(),
                request.district().trim(),
                request.municipality().trim(),
                request.deliveryOption());

        return toResponse(product, loadImages(productId));
    }

    @Transactional
    public void remove(UUID userId, UUID productId) {
        // Take the same row lock as select, request and mark-sold, so removal can't race with them
        productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        Product product = loadOwned(userId, productId);
        requireAvailable(product, "removed");
        product.markRemoved();
        requestCloser.closeOpenRequests(product);
    }

    // ---------- Lists ----------

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(ProductSearchCriteria criteria, int page, int size) {
        validatePaging(page, size);
        if (criteria.keyword() != null && criteria.keyword().length() > MAX_KEYWORD_LENGTH) {
            throw new BadRequestException("keyword must be at most " + MAX_KEYWORD_LENGTH + " characters");
        }
        BigDecimal min = criteria.minPrice();
        BigDecimal max = criteria.maxPrice();
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)) {
            throw new BadRequestException("Prices must be 0 or greater");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new BadRequestException("minPrice must be less than or equal to maxPrice");
        }

        Pageable pageable = PageRequest.of(page, size, sortFor(criteria.sortBy()));
        return toPage(productRepository.findAll(ProductSpecifications.matching(criteria), pageable));
    }

    /** The caller's own listings. status is optional; null means all statuses. */
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> myListings(UUID userId, ProductStatus status, int page, int size) {
        validatePaging(page, size);
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        Page<Product> result = (status == null)
                ? productRepository.findBySeller_Id(userId, pageable)
                : productRepository.findBySeller_IdAndStatus(userId, status, pageable);
        return toPage(result);
    }

    /** Interest-category matches first, then everything else newest first. Own listings excluded. */
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> recommended(UUID userId, int page, int size) {
        validatePaging(page, size);
        List<UUID> categoryIds = userInterestRepository.findCategoryIdsByUserId(userId);
        if (categoryIds.isEmpty()) {
            categoryIds = List.of(NO_CATEGORY);
        }
        // The query sorts itself, so the page request carries no sort
        Pageable pageable = PageRequest.of(page, size);
        return toPage(productRepository.findRecommended(userId, categoryIds, pageable));
    }

    /** Public: the available listings of one visible user. */
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listingsOfUser(UUID userId, int page, int size) {
        validatePaging(page, size);
        userRepository.findById(userId)
                .filter(User::canLogin)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        return toPage(productRepository.findBySeller_IdAndStatus(userId, ProductStatus.AVAILABLE, pageable));
    }

    // ---------- Helpers ----------

    private static void validatePaging(int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }

    /** Converts a page of entities to DTOs, loading the images of the whole page in one query. */
    private PageResponse<ProductResponse> toPage(Page<Product> result) {
        List<UUID> ids = result.getContent().stream().map(Product::getId).toList();
        Map<UUID, List<ProductImageResponse>> imagesByProduct = ids.isEmpty()
                ? Map.of()
                : imageRepository.findByProduct_IdInOrderByDisplayOrderAsc(ids).stream()
                .collect(Collectors.groupingBy(
                        i -> i.getProduct().getId(),
                        LinkedHashMap::new,
                        Collectors.mapping(
                                i -> new ProductImageResponse(i.getId(), i.getImageUrl(), i.getDisplayOrder()),
                                Collectors.toList())));

        return PageResponse.from(result,
                p -> toResponse(p, imagesByProduct.getOrDefault(p.getId(), List.of())));
    }

    /** The id is always the last sort key, so equal prices or dates never reshuffle between pages. */
    private static Sort sortFor(ProductSortBy sortBy) {
        ProductSortBy effective = sortBy == null ? ProductSortBy.LATEST : sortBy;
        Sort primary = switch (effective) {
            case LATEST -> Sort.by(Sort.Direction.DESC, "createdAt");
            case PRICE_LOW_TO_HIGH -> Sort.by(Sort.Direction.ASC, "price").and(Sort.by(Sort.Direction.DESC, "createdAt"));
            case PRICE_HIGH_TO_LOW -> Sort.by(Sort.Direction.DESC, "price").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        };
        return primary.and(Sort.by(Sort.Direction.ASC, "id"));
    }

    /** Finds the product and checks ownership. Hides removed listings from non-owners. */
    private Product loadOwned(UUID userId, UUID productId) {
        Product product = productRepository.findWithDetailsById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (!product.isOwnedBy(userId)) {
            if (product.getStatus() == ProductStatus.REMOVED) {
                throw new ResourceNotFoundException("Product not found");
            }
            throw new ForbiddenException("You do not have permission to modify this listing");
        }
        return product;
    }

    private void requireAvailable(Product product, String action) {
        if (product.getStatus() == ProductStatus.SOLD) {
            throw new ConflictException("A sold listing cannot be " + action);
        }
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ConflictException("This listing has already been removed");
        }
    }

    private boolean canSeeRemoved(Product product, AuthenticatedUser viewer) {
        return viewer != null
                && (viewer.role() == UserRole.ADMIN || product.isOwnedBy(viewer.id()));
    }

    private List<ProductImageResponse> loadImages(UUID productId) {
        return imageRepository.findByProduct_IdOrderByDisplayOrderAsc(productId).stream()
                .map(i -> new ProductImageResponse(i.getId(), i.getImageUrl(), i.getDisplayOrder()))
                .toList();
    }

    private ProductResponse toResponse(Product p, List<ProductImageResponse> images) {
        User seller = p.getSeller();
        return new ProductResponse(
                p.getId(),
                p.getTitle(),
                p.getDescription(),
                p.getPrice(),
                CURRENCY,
                p.getCondition(),
                new ProductResponse.CategorySummary(p.getCategory().getId(), p.getCategory().getName()),
                images,
                p.getDistrict(),
                p.getMunicipality(),
                p.getDeliveryOption(),
                p.getStatus(),
                new ProductResponse.SellerSummary(seller.getId(), seller.getFullName(),
                        seller.getProfileImageUrl(), seller.getDistrict(), seller.getPhone()),
                p.getCreatedAt());
    }
}