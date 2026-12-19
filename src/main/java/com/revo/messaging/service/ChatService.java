package com.revo.messaging.service;

import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.common.exception.TooManyRequestsException;
import com.revo.common.util.SlidingWindowRateLimiter;
import com.revo.messaging.dto.MessageResponse;
import com.revo.messaging.dto.ReadReceiptResponse;
import com.revo.messaging.entity.Conversation;
import com.revo.messaging.entity.ConversationStatus;
import com.revo.messaging.entity.Message;
import com.revo.messaging.repository.ConversationRepository;
import com.revo.messaging.repository.MessageRepository;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.repository.NotificationRepository;
import com.revo.notification.service.NotificationService;
import com.revo.product.entity.Product;
import com.revo.product.repository.ProductRepository;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.user.entity.User;
import com.revo.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class ChatService {

    private static final int MAX_CONTENT_LENGTH = 2000;

    public record SentMessage(MessageResponse message, UUID recipientId) {
    }

    public record ReadResult(ReadReceiptResponse receipt, UUID recipientId) {
    }

    private final ConversationRepository conversationRepository;
    private final ConversationService conversationService;
    private final MessageRepository messageRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;

    /** 30 messages per user per minute. In memory, so single-instance only, like the other limiters. */
    private final SlidingWindowRateLimiter sendLimiter =
            new SlidingWindowRateLimiter(30, Duration.ofMinutes(1));

    public ChatService(ConversationRepository conversationRepository,
                       ConversationService conversationService,
                       MessageRepository messageRepository,
                       ProductRepository productRepository,
                       UserRepository userRepository,
                       NotificationService notificationService,
                       NotificationRepository notificationRepository) {
        this.conversationRepository = conversationRepository;
        this.conversationService = conversationService;
        this.messageRepository = messageRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public SentMessage send(UUID senderId, UUID conversationId, String rawContent) {
        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty()) {
            throw new BadRequestException("Message cannot be empty");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new BadRequestException("Message must be at most " + MAX_CONTENT_LENGTH + " characters");
        }
        if (!sendLimiter.tryAcquire(senderId.toString())) {
            throw new TooManyRequestsException("Too many messages. Please slow down.");
        }

        // Lock the product row first, like select, release and mark-sold do,
        // so a message can't slip in while the chat is being closed.
        UUID productId = conversationRepository.findProductIdById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));

        // Loaded after the lock, so the status is current. Non-participants get a 404.
        Conversation conversation = conversationService.loadForParticipant(conversationId, senderId);
        if (conversation.getStatus() != ConversationStatus.ACTIVE) {
            throw new ConflictException("This conversation is read-only");
        }

        User sender = userRepository.findById(senderId)
                .filter(User::canLogin)
                .orElseThrow(() -> new ForbiddenException("Your account cannot send messages"));

        PurchaseRequest request = conversation.getPurchaseRequest();
        Product product = request.getProduct();
        User recipient = product.isOwnedBy(senderId) ? request.getBuyer() : product.getSeller();

        Message saved = messageRepository.save(new Message(conversation, sender, content));

        // One unread "new message" notification per request, not one per message
        if (!notificationRepository.existsByUser_IdAndTypeAndRelatedRequest_IdAndReadFalse(
                recipient.getId(), NotificationType.NEW_MESSAGE, request.getId())) {
            notificationService.create(
                    recipient,
                    NotificationType.NEW_MESSAGE,
                    sender.getFullName() + " sent you a message about \"" + product.getTitle() + "\"",
                    product,
                    request);
        }

        return new SentMessage(MessageResponse.from(saved), recipient.getId());
    }

    @Transactional
    public ReadResult markRead(UUID userId, UUID conversationId) {
        Conversation conversation = conversationService.loadForParticipant(conversationId, userId);
        int updated = messageRepository.markRead(conversationId, userId, Instant.now());

        PurchaseRequest request = conversation.getPurchaseRequest();
        notificationService.markNewMessageRead(userId, request.getId());

        Product product = request.getProduct();
        User other = product.isOwnedBy(userId) ? request.getBuyer() : product.getSeller();
        return new ReadResult(new ReadReceiptResponse(conversationId, updated), other.getId());
    }
}