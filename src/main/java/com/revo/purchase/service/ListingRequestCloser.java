package com.revo.purchase.service;

import com.revo.messaging.entity.Conversation;
import com.revo.messaging.repository.ConversationRepository;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.service.NotificationService;
import com.revo.product.entity.Product;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.purchase.entity.PurchaseRequestStatus;
import com.revo.purchase.repository.PurchaseRequestRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class ListingRequestCloser {

    private final PurchaseRequestRepository requestRepository;
    private final ConversationRepository conversationRepository;
    private final NotificationService notificationService;

    public ListingRequestCloser(PurchaseRequestRepository requestRepository,
                                ConversationRepository conversationRepository,
                                NotificationService notificationService) {
        this.requestRepository = requestRepository;
        this.conversationRepository = conversationRepository;
        this.notificationService = notificationService;
    }

    /** Call this inside the transaction that removes the listing. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeOpenRequests(Product product) {
        List<PurchaseRequest> open = requestRepository.findByProduct_IdAndStatusIn(
                product.getId(), List.of(PurchaseRequestStatus.PENDING, PurchaseRequestStatus.SELECTED));

        for (PurchaseRequest request : open) {
            if (request.getStatus() == PurchaseRequestStatus.SELECTED) {
                request.release();
                conversationRepository.findByPurchaseRequest_Id(request.getId())
                        .ifPresent(Conversation::markReadOnly);
                notificationService.create(
                        request.getBuyer(),
                        NotificationType.SELECTION_RELEASED,
                        "\"" + product.getTitle() + "\" was removed by the seller, so your selection was released.",
                        product,
                        request);
            } else {
                request.reject();
                notificationService.create(
                        request.getBuyer(),
                        NotificationType.REQUEST_REJECTED,
                        "\"" + product.getTitle() + "\" was removed by the seller, so your request was closed.",
                        product,
                        request);
            }
        }
    }
}