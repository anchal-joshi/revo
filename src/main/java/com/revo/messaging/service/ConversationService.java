package com.revo.messaging.service;

import com.revo.common.api.PageResponse;
import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.messaging.dto.ConversationResponse;
import com.revo.messaging.dto.MessageResponse;
import com.revo.messaging.dto.ReadReceiptResponse;
import com.revo.messaging.entity.Conversation;
import com.revo.messaging.entity.Message;
import com.revo.messaging.repository.ConversationRepository;
import com.revo.messaging.repository.MessageRepository;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductImage;
import com.revo.product.repository.ProductImageRepository;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.revo.notification.service.NotificationService;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ConversationService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ProductImageRepository imageRepository;
    private final NotificationService notificationService;

    public ConversationService(ConversationRepository conversationRepository,
                               MessageRepository messageRepository,
                               ProductImageRepository imageRepository,
                               NotificationService notificationService) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.imageRepository = imageRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ConversationResponse> list(UUID userId, int page, int size) {
        validatePaging(page, size);
        Page<Conversation> result = conversationRepository.findAllForUser(userId, PageRequest.of(page, size));
        Extras extras = loadExtras(result.getContent(), userId);
        return PageResponse.from(result, c -> toResponse(c, userId, extras));
    }

    @Transactional(readOnly = true)
    public ConversationResponse get(UUID userId, UUID conversationId) {
        Conversation conversation = loadForParticipant(conversationId, userId);
        return toResponse(conversation, userId, loadExtras(List.of(conversation), userId));
    }

    /** Newest messages first. Page 0 holds the latest messages. */
    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> messages(UUID userId, UUID conversationId, int page, int size) {
        validatePaging(page, size);
        loadForParticipant(conversationId, userId);

        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        return PageResponse.from(messageRepository.findByConversation_Id(conversationId, pageable),
                MessageResponse::from);
    }

    /** Marks the other person's unread messages as read. Allowed on read-only conversations too. */
    @Transactional
    public ReadReceiptResponse markRead(UUID userId, UUID conversationId) {
        Conversation conversation = loadForParticipant(conversationId, userId);
        int updated = messageRepository.markRead(conversationId, userId, Instant.now());
        notificationService.markNewMessageRead(userId, conversation.getPurchaseRequest().getId());
        return new ReadReceiptResponse(conversationId, updated);
    }

    // ---------- Shared with the WebSocket code in the next step ----------

    /** Only the listing's seller and that request's buyer may open it. Everyone else sees a 404. */
    @Transactional(readOnly = true)
    public Conversation loadForParticipant(UUID conversationId, UUID userId) {
        Conversation conversation = conversationRepository.findWithDetailsById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        PurchaseRequest request = conversation.getPurchaseRequest();
        boolean isSeller = request.getProduct().isOwnedBy(userId);
        boolean isBuyer = request.isBuyer(userId);
        if (!isSeller && !isBuyer) {
            throw new ResourceNotFoundException("Conversation not found");
        }
        return conversation;
    }

    // ---------- Helpers ----------

    /** Last message, unread count and first product image for a whole page, in three queries. */
    private Extras loadExtras(Collection<Conversation> conversations, UUID userId) {
        if (conversations.isEmpty()) {
            return new Extras(Map.of(), Map.of(), Map.of());
        }
        List<UUID> conversationIds = conversations.stream().map(Conversation::getId).toList();
        List<UUID> productIds = conversations.stream()
                .map(c -> c.getPurchaseRequest().getProduct().getId())
                .distinct()
                .toList();

        Map<UUID, Message> last = new HashMap<>();
        for (Message m : messageRepository.findLatestPerConversation(conversationIds)) {
            last.putIfAbsent(m.getConversation().getId(), m);
        }

        Map<UUID, Long> unread = new HashMap<>();
        for (Object[] row : messageRepository.countUnread(conversationIds, userId)) {
            unread.put((UUID) row[0], (Long) row[1]);
        }

        Map<UUID, String> images = new HashMap<>();
        for (ProductImage image : imageRepository.findByProduct_IdInOrderByDisplayOrderAsc(productIds)) {
            images.putIfAbsent(image.getProduct().getId(), image.getImageUrl());
        }
        return new Extras(last, unread, images);
    }

    private ConversationResponse toResponse(Conversation c, UUID userId, Extras extras) {
        PurchaseRequest request = c.getPurchaseRequest();
        Product product = request.getProduct();
        User other = product.isOwnedBy(userId) ? request.getBuyer() : product.getSeller();

        Message lastMessage = extras.last().get(c.getId());
        return new ConversationResponse(
                c.getId(),
                request.getId(),
                new ConversationResponse.ProductSummary(
                        product.getId(), product.getTitle(),
                        extras.images().get(product.getId()), product.getStatus()),
                new ConversationResponse.ParticipantSummary(
                        other.getId(), other.getFullName(), other.getProfileImageUrl()),
                c.getStatus(),
                c.getCreatedAt(),
                lastMessage == null ? null : MessageResponse.from(lastMessage),
                extras.unread().getOrDefault(c.getId(), 0L));
    }

    private static void validatePaging(int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
    }

    private record Extras(Map<UUID, Message> last, Map<UUID, Long> unread, Map<UUID, String> images) {
    }
}