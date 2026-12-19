package com.revo.admin.service;

import com.revo.admin.dto.AdminUserDetailResponse;
import com.revo.admin.dto.AdminUserSummaryResponse;
import com.revo.admin.repository.AdminUserSpecifications;
import com.revo.auth.entity.RefreshToken;
import com.revo.auth.repository.RefreshTokenRepository;
import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.user.entity.User;
import com.revo.user.entity.UserRole;
import com.revo.user.entity.UserStatus;
import com.revo.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_KEYWORD_LENGTH = 100;

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public AdminUserService(UserRepository userRepository,
                            ProductRepository productRepository,
                            RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserSummaryResponse> list(String keyword, UserStatus status, UserRole role,
                                                       int page, int size) {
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
        return PageResponse.from(
                userRepository.findAll(AdminUserSpecifications.matching(keyword, status, role), pageable),
                AdminUserService::toSummary);
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse get(UUID userId) {
        return toDetail(findOrThrow(userId));
    }

    @Transactional
    public AdminUserDetailResponse updateStatus(UUID adminId, UUID userId, UserStatus newStatus, String reason) {
        if (newStatus != UserStatus.ACTIVE && newStatus != UserStatus.SUSPENDED) {
            throw new BadRequestException("status must be ACTIVE or SUSPENDED");
        }

        User target = findOrThrow(userId);

        // Covers an admin suspending themselves as well
        if (target.getRole() == UserRole.ADMIN) {
            throw new ForbiddenException("Administrator accounts cannot be changed here");
        }
        if (target.getStatus() == UserStatus.DELETION_PENDING || target.getStatus() == UserStatus.DELETED) {
            throw new ConflictException("This account is being deleted and cannot be changed");
        }

        String cleanReason = (reason == null || reason.isBlank()) ? null : reason.trim();

        if (newStatus == UserStatus.SUSPENDED) {
            if (cleanReason == null) {
                throw new BadRequestException("reason is required when suspending an account");
            }
            if (target.getStatus() == UserStatus.SUSPENDED) {
                throw new ConflictException("This account is already suspended");
            }
            target.suspend(adminId, cleanReason);
            // Their refresh tokens die now; their access token is refused by the JWT filter immediately
            refreshTokenRepository.findByUser_IdAndRevokedAtIsNull(userId).forEach(RefreshToken::revoke);
        } else {
            if (target.getStatus() != UserStatus.SUSPENDED) {
                throw new ConflictException("This account is not suspended");
            }
            target.reactivate(adminId, cleanReason);
        }

        log.info("Admin {} changed status of user {} to {}", adminId, userId, newStatus);
        return toDetail(target);
    }

    // ---------- Helpers ----------

    private User findOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private static AdminUserSummaryResponse toSummary(User u) {
        return new AdminUserSummaryResponse(
                u.getId(), u.getFullName(), u.getEmail(), u.getPhone(),
                u.getDistrict(), u.getMunicipality(), u.getRole(), u.getStatus(),
                u.isEmailVerified(), u.getCreatedAt());
    }

    private AdminUserDetailResponse toDetail(User u) {
        return new AdminUserDetailResponse(
                u.getId(), u.getFullName(), u.getEmail(), u.getPhone(),
                u.getDistrict(), u.getMunicipality(), u.getBio(), u.getProfileImageUrl(),
                u.getRole(), u.getStatus(), u.isEmailVerified(), u.getCreatedAt(),
                u.getDeletionRequestedAt(),
                u.getStatusReason(), u.getStatusChangedAt(), u.getStatusChangedBy(),
                productRepository.countBySeller_IdAndStatus(u.getId(), ProductStatus.AVAILABLE),
                productRepository.countBySeller_IdAndStatus(u.getId(), ProductStatus.SOLD),
                productRepository.countBySeller_IdAndStatus(u.getId(), ProductStatus.REMOVED));
    }
}