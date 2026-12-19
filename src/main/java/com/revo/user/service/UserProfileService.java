package com.revo.user.service;

import com.revo.category.entity.Category;
import com.revo.category.repository.CategoryRepository;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.UnauthorizedException;
import com.revo.user.dto.InterestCategoryResponse;
import com.revo.user.dto.InterestsResponse;
import com.revo.user.dto.MyProfileResponse;
import com.revo.user.dto.UpdateInterestsRequest;
import com.revo.user.dto.UpdateProfileRequest;
import com.revo.user.entity.CustomInterest;
import com.revo.user.entity.User;
import com.revo.user.entity.UserInterest;
import com.revo.user.repository.CustomInterestRepository;
import com.revo.user.repository.UserInterestRepository;
import com.revo.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.revo.common.exception.ResourceNotFoundException;
import com.revo.user.dto.PublicProfileResponse;

import com.revo.common.storage.ImageStorageService;
import com.revo.common.storage.StoredImage;
import com.revo.common.util.TransactionCallbacks;
import org.springframework.web.multipart.MultipartFile;

import com.revo.review.repository.ReviewRepository;
import java.util.List;
@Service
public class UserProfileService {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final UserInterestRepository userInterestRepository;
    private final CustomInterestRepository customInterestRepository;
    private final ProductRepository productRepository;
    private final ImageStorageService imageStorageService;
    private final ReviewRepository reviewRepository;

    public UserProfileService(UserRepository userRepository,
                              CategoryRepository categoryRepository,
                              UserInterestRepository userInterestRepository,
                              CustomInterestRepository customInterestRepository,
                              ImageStorageService imageStorageService,
                              ProductRepository productRepository,
                              ReviewRepository reviewRepository) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.userInterestRepository = userInterestRepository;
        this.customInterestRepository = customInterestRepository;
        this.imageStorageService = imageStorageService;
        this.productRepository = productRepository;
        this.reviewRepository = reviewRepository;
    }

    // ---------- Profile ----------

    @Transactional(readOnly = true)
    public MyProfileResponse getMyProfile(UUID userId) {
        User user = loadUser(userId);
        return toMyProfile(user, loadInterests(userId));
    }

    @Transactional
    public MyProfileResponse updateMyProfile(UUID userId, UpdateProfileRequest request) {
        User user = loadUser(userId);
        user.updateProfile(
                request.fullName().trim(),
                request.phone().trim(),
                request.district().trim(),
                request.municipality().trim(),
                blankToNull(request.bio()));
        return toMyProfile(user, loadInterests(userId));
    }

    // ---------- Interests ----------

    @Transactional(readOnly = true)
    public InterestsResponse getMyInterests(UUID userId) {
        loadUser(userId);
        return loadInterests(userId);
    }

    @Transactional
    public InterestsResponse replaceMyInterests(UUID userId, UpdateInterestsRequest request) {
        User user = loadUser(userId);
        replaceCategoryInterests(user, request.interestCategoryIds());
        replaceCustomInterests(user, request.customInterests());
        return loadInterests(userId);
    }

    private void replaceCategoryInterests(User user, List<UUID> rawIds) {
        Set<UUID> requestedIds = rawIds == null ? Set.of() : new LinkedHashSet<>(rawIds);

        List<UserInterest> existing = userInterestRepository.findAllWithCategoryByUserId(user.getId());
        Set<UUID> existingCategoryIds = existing.stream()
                .map(ui -> ui.getCategory().getId())
                .collect(Collectors.toSet());

        Map<UUID, Category> requested = categoryRepository.findAllById(requestedIds).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));

        if (requested.size() != requestedIds.size()) {
            throw new BadRequestException("One or more selected interest categories are invalid");
        }
        for (Category category : requested.values()) {
            // Keeping an old interest whose category was deactivated is fine; adding one is not.
            if (!category.isActive() && !existingCategoryIds.contains(category.getId())) {
                throw new BadRequestException("One or more selected interest categories are invalid");
            }
        }

        List<UserInterest> toRemove = existing.stream()
                .filter(ui -> !requestedIds.contains(ui.getCategory().getId()))
                .toList();
        List<UserInterest> toAdd = requested.values().stream()
                .filter(c -> !existingCategoryIds.contains(c.getId()))
                .map(c -> new UserInterest(user, c))
                .toList();

        userInterestRepository.deleteAll(toRemove);
        userInterestRepository.saveAll(toAdd);
    }

    private void replaceCustomInterests(User user, List<String> rawNames) {
        // Trim, drop blanks, remove case-insensitive duplicates (keeps the first spelling)
        Map<String, String> requested = new LinkedHashMap<>();
        if (rawNames != null) {
            for (String name : rawNames) {
                String trimmed = name.trim();
                if (!trimmed.isEmpty()) {
                    requested.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
                }
            }
        }

        List<CustomInterest> existing = customInterestRepository.findByUser_IdOrderByCreatedAtAsc(user.getId());
        Set<String> existingKeys = existing.stream()
                .map(ci -> ci.getInterestName().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        List<CustomInterest> toRemove = existing.stream()
                .filter(ci -> !requested.containsKey(ci.getInterestName().toLowerCase(Locale.ROOT)))
                .toList();
        List<CustomInterest> toAdd = requested.entrySet().stream()
                .filter(e -> !existingKeys.contains(e.getKey()))
                .map(e -> new CustomInterest(user, e.getValue()))
                .toList();

        customInterestRepository.deleteAll(toRemove);
        customInterestRepository.saveAll(toAdd);
    }

    // ---------- Helpers ----------

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));
    }

    private InterestsResponse loadInterests(UUID userId) {
        List<InterestCategoryResponse> categories = userInterestRepository
                .findAllWithCategoryByUserId(userId).stream()
                .map(ui -> new InterestCategoryResponse(ui.getCategory().getId(), ui.getCategory().getName()))
                .sorted(Comparator.comparing(InterestCategoryResponse::name))
                .toList();

        List<String> custom = customInterestRepository.findByUser_IdOrderByCreatedAtAsc(userId).stream()
                .map(CustomInterest::getInterestName)
                .toList();

        return new InterestsResponse(categories, custom);
    }

    private MyProfileResponse toMyProfile(User user, InterestsResponse interests) {
        long active = productRepository.countBySeller_IdAndStatus(user.getId(), ProductStatus.AVAILABLE);
        long sold = productRepository.countBySeller_IdAndStatus(user.getId(), ProductStatus.SOLD);
        RatingStats rating = ratingStats(user.getId());
        return new MyProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.isEmailVerified(),
                user.getRole(),
                user.getStatus(),
                user.getProfileImageUrl(),
                user.getBio(),
                user.getPhone(),
                user.getDistrict(),
                user.getMunicipality(),
                user.getCreatedAt(),
                interests.interests(),
                interests.customInterests(),
                active,    // activeListingsCount: real value arrives with products (Stage 4)
                sold,    // soldListingsCount: Stage 4
                rating.average(),
                rating.total()
        );
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private record RatingStats(Double average, long total) {
    }

    /** Average rounded to one decimal, or null when the user has no reviews. */
    private RatingStats ratingStats(UUID userId) {
        Object[] row = reviewRepository.ratingSummary(userId).get(0);
        Double average = (Double) row[0];
        long total = (Long) row[1];
        Double rounded = (average == null) ? null : Math.round(average * 10.0) / 10.0;
        return new RatingStats(rounded, total);
    }

    // ---------- Profile ----------

    @Transactional(readOnly = true)
    public PublicProfileResponse getPublicProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .filter(User::canLogin)   // verified and ACTIVE
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        RatingStats rating = ratingStats(user.getId());

        return new PublicProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getProfileImageUrl(),
                user.getBio(),
                user.getPhone(),
                user.getDistrict(),
                user.getMunicipality(),
                user.getCreatedAt(),
                productRepository.countBySeller_IdAndStatus(user.getId(), ProductStatus.AVAILABLE),
                productRepository.countBySeller_IdAndStatus(user.getId(), ProductStatus.SOLD),
                rating.average(),
                rating.total()
        );
    }

    @Transactional
    public MyProfileResponse updateProfileImage(UUID userId, MultipartFile file) {
        User user = loadUser(userId);
        String oldKey = user.getProfileImageStorageKey();

        StoredImage stored = imageStorageService.uploadProfileImage(file);
        // If the database save fails, remove the file we just uploaded
        TransactionCallbacks.afterRollback(() -> imageStorageService.delete(stored.storageKey()));

        user.changeProfileImage(stored.url(), stored.storageKey());

        // Remove the previous picture only after the new one is safely committed
        TransactionCallbacks.afterCommit(() -> imageStorageService.delete(oldKey));

        return toMyProfile(user, loadInterests(userId));
    }
}