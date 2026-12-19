package com.revo.user.service;

import com.revo.auth.entity.EmailVerificationToken;
import com.revo.auth.entity.RefreshToken;
import com.revo.auth.repository.EmailVerificationTokenRepository;
import com.revo.auth.repository.RefreshTokenRepository;
import com.revo.cart.repository.CartItemRepository;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.TooManyRequestsException;
import com.revo.common.exception.UnauthorizedException;
import com.revo.common.storage.ImageStorageService;
import com.revo.common.util.SecureTokens;
import com.revo.common.util.SlidingWindowRateLimiter;
import com.revo.common.util.TransactionCallbacks;
import com.revo.messaging.entity.Conversation;
import com.revo.messaging.repository.ConversationRepository;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.repository.NotificationRepository;
import com.revo.notification.service.NotificationService;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.purchase.entity.PurchaseRequestStatus;
import com.revo.purchase.repository.PurchaseRequestRepository;
import com.revo.purchase.service.ListingRequestCloser;
import com.revo.user.dto.AccountDeletionResponse;
import com.revo.user.entity.User;
import com.revo.user.entity.UserRole;
import com.revo.user.entity.UserStatus;
import com.revo.user.repository.CustomInterestRepository;
import com.revo.user.repository.UserInterestRepository;
import com.revo.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class AccountDeletionService {

    private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);

    private static final List<PurchaseRequestStatus> ACTIVE_STATUSES =
            List.of(PurchaseRequestStatus.PENDING, PurchaseRequestStatus.SELECTED);

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final PurchaseRequestRepository requestRepository;
    private final ConversationRepository conversationRepository;
    private final CartItemRepository cartRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final UserInterestRepository userInterestRepository;
    private final CustomInterestRepository customInterestRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailVerificationTokenRepository verificationTokenRepository;
    private final ListingRequestCloser requestCloser;
    private final ImageStorageService imageStorageService;
    private final PasswordEncoder passwordEncoder;

    /** 5 attempts per user per 15 minutes. In memory, single instance, like the other limiters. */
    private final SlidingWindowRateLimiter attempts =
            new SlidingWindowRateLimiter(5, Duration.ofMinutes(15));

    public AccountDeletionService(UserRepository userRepository,
                                  ProductRepository productRepository,
                                  PurchaseRequestRepository requestRepository,
                                  ConversationRepository conversationRepository,
                                  CartItemRepository cartRepository,
                                  NotificationRepository notificationRepository,
                                  NotificationService notificationService,
                                  UserInterestRepository userInterestRepository,
                                  CustomInterestRepository customInterestRepository,
                                  RefreshTokenRepository refreshTokenRepository,
                                  EmailVerificationTokenRepository verificationTokenRepository,
                                  ListingRequestCloser requestCloser,
                                  ImageStorageService imageStorageService,
                                  PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.requestRepository = requestRepository;
        this.conversationRepository = conversationRepository;
        this.cartRepository = cartRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.userInterestRepository = userInterestRepository;
        this.customInterestRepository = customInterestRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.verificationTokenRepository = verificationTokenRepository;
        this.requestCloser = requestCloser;
        this.imageStorageService = imageStorageService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AccountDeletionResponse delete(UUID userId, String password) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));

        if (user.getRole() == UserRole.ADMIN) {
            throw new ForbiddenException("Administrator accounts cannot be deleted here");
        }
        if (!attempts.tryAcquire(userId.toString())) {
            throw new TooManyRequestsException("Too many attempts. Please try again later.");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BadRequestException("Password is incorrect");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ConflictException("This account cannot be deleted in its current state");
        }

        // 1. Close every open deal, while the data is still intact
        removeActiveListings(userId);
        cancelActiveRequests(userId);

        // 2. Personal and session data
        cartRepository.clearByUserId(userId);
        notificationRepository.deleteAllByUserId(userId);
        userInterestRepository.deleteAll(userInterestRepository.findAllWithCategoryByUserId(userId));
        customInterestRepository.deleteAll(customInterestRepository.findByUser_IdOrderByCreatedAtAsc(userId));
        refreshTokenRepository.findByUser_IdAndRevokedAtIsNull(userId).forEach(RefreshToken::revoke);
        verificationTokenRepository.findByUser_IdAndUsedAtIsNull(userId)
                .forEach(EmailVerificationToken::markUsed);

        // 3. Anonymize the row. Keep a hash of the email so it stays reserved.
        String profileImageKey = user.getProfileImageStorageKey();
        String emailHash = SecureTokens.sha256(user.getEmail());
        user.anonymizeAfterDeletion(
                "deleted-" + userId + "@deleted.invalid",
                passwordEncoder.encode(SecureTokens.generate()),
                emailHash);

        // 4. Only after the database change is committed, delete the picture from Cloudinary
        TransactionCallbacks.afterCommit(() -> imageStorageService.delete(profileImageKey));

        log.info("User {} deleted their account", userId);
        return new AccountDeletionResponse(user.getStatus(), user.getDeletedAt());
    }

    // ---------- Helpers ----------

    /** Same cleanup as a normal removal: buyers are notified, chats become read-only. */
    private void removeActiveListings(UUID sellerId) {
        for (UUID productId : productRepository.findIdsBySellerAndStatus(sellerId, ProductStatus.AVAILABLE)) {
            Product product = productRepository.findByIdForUpdate(productId).orElse(null);
            // Re-check after the lock: another request may have changed it meanwhile
            if (product == null || product.getStatus() != ProductStatus.AVAILABLE) {
                continue;
            }
            product.markRemoved();
            requestCloser.closeOpenRequests(product);
        }
    }

    /** The user's own pending or selected requests on other people's listings. */
    private void cancelActiveRequests(UUID buyerId) {
        List<UUID> productIds = new ArrayList<>(
                requestRepository.findProductIdsByBuyerAndStatuses(buyerId, ACTIVE_STATUSES));
        Collections.sort(productIds);

        for (UUID productId : productIds) {
            Product product = productRepository.findByIdForUpdate(productId).orElse(null);
            if (product == null) {
                continue;
            }
            for (PurchaseRequest request : requestRepository
                    .findByProduct_IdAndBuyer_IdAndStatusIn(productId, buyerId, ACTIVE_STATUSES)) {
                boolean wasSelected = request.getStatus() == PurchaseRequestStatus.SELECTED;
                request.cancel();

                if (wasSelected) {
                    conversationRepository.findByPurchaseRequest_Id(request.getId())
                            .ifPresent(Conversation::markReadOnly);
                    // No buyer name here: it is about to be anonymized
                    notificationService.create(
                            product.getSeller(),
                            NotificationType.SELECTION_RELEASED,
                            "The selected buyer deleted their account, so the request for \""
                                    + product.getTitle() + "\" was cancelled. You can select another applicant.",
                            product,
                            request);
                }
            }
        }
    }
}