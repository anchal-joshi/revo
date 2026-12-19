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

import java.util.List;
import java.util.UUID;

@Service
public class SaleService {

    private final ProductRepository productRepository;
    private final PurchaseRequestRepository requestRepository;
    private final ConversationRepository conversationRepository;
    private final NotificationService notificationService;
    private final PurchaseRequestMapper mapper;

    public SaleService(ProductRepository productRepository,
                       PurchaseRequestRepository requestRepository,
                       ConversationRepository conversationRepository,
                       NotificationService notificationService,
                       PurchaseRequestMapper mapper) {
        this.productRepository = productRepository;
        this.requestRepository = requestRepository;
        this.conversationRepository = conversationRepository;
        this.notificationService = notificationService;
        this.mapper = mapper;
    }

    @Transactional
    public PurchaseRequestResponse markSold(UUID ownerId, UUID productId, UUID purchaseRequestId) {
        // 1. Lock the product row. Select, request, release and sale on this listing now queue up.
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        // 2. Owner and status checks
        if (!product.isOwnedBy(ownerId)) {
            if (product.getStatus() == ProductStatus.REMOVED) {
                throw new ResourceNotFoundException("Product not found");
            }
            throw new ForbiddenException("Only the listing owner can mark it as sold");
        }
        if (product.getStatus() == ProductStatus.SOLD) {
            throw new ConflictException("This product has already been sold");
        }
        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ConflictException("This listing has been removed");
        }

        // 3. The supplied request must be this product's currently selected request
        PurchaseRequest selected = requestRepository.findWithDetailsById(purchaseRequestId)
                .filter(r -> r.getProduct().getId().equals(productId))
                .orElseThrow(() -> new ResourceNotFoundException("Purchase request not found"));
        if (selected.getStatus() != PurchaseRequestStatus.SELECTED) {
            throw new ConflictException("The sale can only be completed with the currently selected request");
        }

        // 4. The buyer comes from the selected request, never from the client
        product.markSold(selected.getBuyer());

        // 5. Selected request: completed. Its chat becomes read-only.
        selected.complete();
        conversationRepository.findByPurchaseRequest_Id(selected.getId())
                .ifPresent(Conversation::markReadOnly);

        // 6. Everyone else still waiting: closed, and told the item is gone
        List<PurchaseRequest> others =
                requestRepository.findByProduct_IdAndStatus(productId, PurchaseRequestStatus.PENDING);
        for (PurchaseRequest other : others) {
            other.closeAsSold();
            notificationService.create(
                    other.getBuyer(),
                    NotificationType.PRODUCT_SOLD,
                    "\"" + product.getTitle() + "\" has been sold to another buyer.",
                    product,
                    other);
        }

        return mapper.toResponse(selected);
    }
}