package com.revo.purchase.service;

import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ForbiddenException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.messaging.entity.Conversation;
import com.revo.messaging.repository.ConversationRepository;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.service.NotificationService;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.purchase.dto.PurchaseRequestResponse;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.purchase.entity.PurchaseRequestStatus;
import com.revo.purchase.repository.PurchaseRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class PurchaseRequestWorkflowService {

    private final PurchaseRequestRepository requestRepository;
    private final ProductRepository productRepository;
    private final ConversationRepository conversationRepository;
    private final NotificationService notificationService;
    private final PurchaseRequestMapper mapper;

    public PurchaseRequestWorkflowService(PurchaseRequestRepository requestRepository,
                                          ProductRepository productRepository,
                                          ConversationRepository conversationRepository,
                                          NotificationService notificationService,
                                          PurchaseRequestMapper mapper) {
        this.requestRepository = requestRepository;
        this.productRepository = productRepository;
        this.conversationRepository = conversationRepository;
        this.notificationService = notificationService;
        this.mapper = mapper;
    }

    // ---------- Seller actions ----------

    @Transactional
    public PurchaseRequestResponse select(UUID ownerId, UUID requestId) {
        PurchaseRequest request = loadLocked(requestId);
        Product product = request.getProduct();
        requireOwner(request, ownerId);

        if (product.getStatus() != ProductStatus.AVAILABLE) {
            throw new ConflictException("This listing is no longer available");
        }
        if (request.getStatus() != PurchaseRequestStatus.PENDING) {
            throw new ConflictException("Only a pending request can be selected");
        }
        if (requestRepository.existsByProduct_IdAndStatus(product.getId(), PurchaseRequestStatus.SELECTED)) {
            throw new ConflictException("Another applicant is already selected. Release them first");
        }

        request.select();
        conversationRepository.save(new Conversation(request));

        // Only the selected buyer is told. Other applicants are not notified at selection time.
        notificationService.create(
                request.getBuyer(),
                NotificationType.BUYER_SELECTED,
                product.getSeller().getFullName() + " selected you for \"" + product.getTitle()
                        + "\". You can now chat to arrange the sale.",
                product,
                request);

        return mapper.toResponse(request);
    }

    @Transactional
    public PurchaseRequestResponse reject(UUID ownerId, UUID requestId, String reason) {
        PurchaseRequest request = loadLocked(requestId);
        Product product = request.getProduct();
        requireOwner(request, ownerId);

        if (request.getStatus() != PurchaseRequestStatus.PENDING) {
            throw new ConflictException("Only a pending request can be rejected");
        }

        request.reject();

        notificationService.create(
                request.getBuyer(),
                NotificationType.REQUEST_REJECTED,
                "Your request for \"" + product.getTitle() + "\" was declined." + reasonSuffix(reason),
                product,
                request);

        return mapper.toResponse(request);
    }

    @Transactional
    public PurchaseRequestResponse release(UUID ownerId, UUID requestId, String reason) {
        PurchaseRequest request = loadLocked(requestId);
        Product product = request.getProduct();
        requireOwner(request, ownerId);

        if (request.getStatus() != PurchaseRequestStatus.SELECTED) {
            throw new ConflictException("Only the currently selected request can be released");
        }

        request.release();
        makeConversationReadOnly(requestId);

        notificationService.create(
                request.getBuyer(),
                NotificationType.SELECTION_RELEASED,
                "The seller released your selection for \"" + product.getTitle() + "\"." + reasonSuffix(reason),
                product,
                request);

        return mapper.toResponse(request);
    }

    // ---------- Buyer action ----------

    @Transactional
    public PurchaseRequestResponse cancel(UUID buyerId, UUID requestId, String reason) {
        PurchaseRequest request = loadLocked(requestId);
        Product product = request.getProduct();
        requireBuyer(request, buyerId);

        PurchaseRequestStatus before = request.getStatus();
        if (before != PurchaseRequestStatus.PENDING && before != PurchaseRequestStatus.SELECTED) {
            throw new ConflictException("This request can no longer be cancelled");
        }

        request.cancel();

        // A cancelled pending request notifies nobody. A cancelled selection frees the seller to pick again.
        if (before == PurchaseRequestStatus.SELECTED) {
            makeConversationReadOnly(requestId);
            notificationService.create(
                    product.getSeller(),
                    NotificationType.SELECTION_RELEASED,
                    request.getBuyer().getFullName() + " cancelled their request for \"" + product.getTitle()
                            + "\"." + reasonSuffix(reason),
                    product,
                    request);
        }

        return mapper.toResponse(request);
    }

    // ---------- Helpers ----------

    /**
     * Finds the product id, locks that product row, and only then loads the request,
     * so the status we read is current and no other action on this listing runs at the same time.
     */
    private PurchaseRequest loadLocked(UUID requestId) {
        UUID productId = requestRepository.findProductIdById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase request not found"));
        productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase request not found"));
        return requestRepository.findWithDetailsById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase request not found"));
    }

    /** The other party gets 403. Someone unrelated gets 404, so request ids can't be probed. */
    private void requireOwner(PurchaseRequest request, UUID userId) {
        if (request.getProduct().isOwnedBy(userId)) {
            return;
        }
        if (request.isBuyer(userId)) {
            throw new ForbiddenException("Only the listing owner can do this");
        }
        throw new ResourceNotFoundException("Purchase request not found");
    }

    private void requireBuyer(PurchaseRequest request, UUID userId) {
        if (request.isBuyer(userId)) {
            return;
        }
        if (request.getProduct().isOwnedBy(userId)) {
            throw new ForbiddenException("Only the requesting buyer can cancel this request");
        }
        throw new ResourceNotFoundException("Purchase request not found");
    }

    private void makeConversationReadOnly(UUID requestId) {
        conversationRepository.findByPurchaseRequest_Id(requestId).ifPresent(Conversation::markReadOnly);
    }

    private static String reasonSuffix(String reason) {
        return (reason == null || reason.isBlank()) ? "" : " Reason: " + reason.trim();
    }
}