package com.revo.review.service;

import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.common.exception.UnauthorizedException;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.review.dto.CreateReviewRequest;
import com.revo.review.dto.ReviewResponse;
import com.revo.review.entity.Review;
import com.revo.review.repository.ReviewRepository;
import com.revo.user.entity.User;
import com.revo.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ReviewService {

    private static final int MAX_PAGE_SIZE = 100;

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));

    private final ReviewRepository reviewRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public ReviewService(ReviewRepository reviewRepository,
                         ProductRepository productRepository,
                         UserRepository userRepository) {
        this.reviewRepository = reviewRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    // ---------- Writing ----------

    @Transactional
    public ReviewResponse create(UUID reviewerId, CreateReviewRequest request) {
        Product product = productRepository.findWithDetailsById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ResourceNotFoundException("Product not found");
        }
        if (product.getStatus() != ProductStatus.SOLD) {
            throw new ConflictException("Reviews are only allowed after a completed sale");
        }

        // The two parties of the sale come from the product itself, never from the client
        UUID sellerId = product.getSeller().getId();
        UUID buyerId = product.getSoldTo().getId();

        if (!reviewerId.equals(sellerId) && !reviewerId.equals(buyerId)) {
            throw new ForbiddenException("Only the buyer and the seller of this sale can leave a review");
        }
        UUID expectedRevieweeId = reviewerId.equals(sellerId) ? buyerId : sellerId;
        if (!expectedRevieweeId.equals(request.revieweeId())) {
            throw new BadRequestException("revieweeId must be the other party of this sale");
        }

        if (reviewRepository.existsByProduct_IdAndReviewer_Id(product.getId(), reviewerId)) {
            throw new ConflictException("You have already reviewed this sale");
        }

        User reviewer = userRepository.findById(reviewerId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));
        User reviewee = userRepository.findById(expectedRevieweeId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Review saved = reviewRepository.save(new Review(
                product, reviewer, reviewee,
                request.rating().shortValue(),
                blankToNull(request.comment())));
        return toResponse(saved);
    }

    // ---------- Reading ----------

    /** Public: reviews a user has received. Hidden users look like they don't exist. */
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> receivedBy(UUID userId, int page, int size) {
        validatePaging(page, size);
        userRepository.findById(userId)
                .filter(User::canLogin)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return PageResponse.from(
                reviewRepository.findByReviewee_Id(userId, pageable(page, size)),
                ReviewService::toResponse);
    }

    /** The caller's own written reviews. */
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> writtenBy(UUID userId, int page, int size) {
        validatePaging(page, size);
        return PageResponse.from(
                reviewRepository.findByReviewer_Id(userId, pageable(page, size)),
                ReviewService::toResponse);
    }

    /** Public: reviews attached to one listing's sale (at most two). */
    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> forProduct(UUID productId, int page, int size) {
        validatePaging(page, size);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ResourceNotFoundException("Product not found");
        }
        return PageResponse.from(
                reviewRepository.findByProduct_Id(productId, pageable(page, size)),
                ReviewService::toResponse);
    }

    // ---------- Helpers ----------

    private static Pageable pageable(int page, int size) {
        return PageRequest.of(page, size, NEWEST_FIRST);
    }

    private static void validatePaging(int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }

    private static ReviewResponse toResponse(Review r) {
        return new ReviewResponse(
                r.getId(),
                new ReviewResponse.ProductSummary(r.getProduct().getId(), r.getProduct().getTitle()),
                toUser(r.getReviewer()),
                toUser(r.getReviewee()),
                r.getRating(),
                r.getComment(),
                r.getCreatedAt());
    }

    private static ReviewResponse.UserSummary toUser(User u) {
        return new ReviewResponse.UserSummary(u.getId(), u.getFullName(), u.getProfileImageUrl());
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}