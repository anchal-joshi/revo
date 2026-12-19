package com.revo.notification.service;

import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.notification.dto.MarkAllReadResponse;
import com.revo.notification.dto.NotificationResponse;
import com.revo.notification.dto.UnreadCountResponse;
import com.revo.notification.entity.Notification;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.repository.NotificationRepository;
import com.revo.product.entity.Product;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class NotificationService {

    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id"));

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    // ---------- Creating (called by other services, joins their transaction) ----------

    @Transactional
    public void create(User recipient, NotificationType type, String message,
                       Product product, PurchaseRequest request) {
        String safeMessage = message.length() > MAX_MESSAGE_LENGTH
                ? message.substring(0, MAX_MESSAGE_LENGTH - 3) + "..."
                : message;
        notificationRepository.save(new Notification(recipient, type, safeMessage, product, request));
    }

    // ---------- Reading and managing your own ----------

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(UUID userId, boolean unreadOnly, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        Page<Notification> result = unreadOnly
                ? notificationRepository.findByUser_IdAndReadFalse(userId, pageable)
                : notificationRepository.findByUser_Id(userId, pageable);
        return PageResponse.from(result, NotificationService::toResponse);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(UUID userId) {
        return new UnreadCountResponse(notificationRepository.countByUser_IdAndReadFalse(userId));
    }

    @Transactional
    public NotificationResponse markRead(UUID userId, UUID notificationId) {
        Notification notification = findOwned(userId, notificationId);
        notification.markRead();
        return toResponse(notification);
    }

    @Transactional
    public MarkAllReadResponse markAllRead(UUID userId) {
        return new MarkAllReadResponse(notificationRepository.markAllRead(userId, Instant.now()));
    }

    @Transactional
    public void delete(UUID userId, UUID notificationId) {
        notificationRepository.delete(findOwned(userId, notificationId));
    }

    /** Called when the user reads a conversation, so its "new message" notification clears too. */
    @Transactional
    public void markNewMessageRead(UUID userId, UUID requestId) {
        notificationRepository.markReadByRequest(userId, NotificationType.NEW_MESSAGE, requestId, Instant.now());
    }

    // ---------- Helpers ----------

    /** Someone else's notification looks exactly like one that doesn't exist. */
    private Notification findOwned(UUID userId, UUID notificationId) {
        return notificationRepository.findByIdAndUser_Id(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
    }

    private static NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType(),
                n.getMessage(),
                n.getRelatedProduct() == null ? null : n.getRelatedProduct().getId(),
                n.getRelatedRequest() == null ? null : n.getRelatedRequest().getId(),
                n.isRead(),
                n.getCreatedAt(),
                n.getReadAt());
    }
}