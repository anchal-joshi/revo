package com.revo.purchase.service;

import com.revo.common.exception.BadRequestException;
import com.revo.common.exception.ConflictException;
import com.revo.common.exception.ResourceNotFoundException;
import com.revo.common.exception.UnauthorizedException;
import com.revo.notification.entity.NotificationType;
import com.revo.notification.service.NotificationService;
import com.revo.product.entity.DeliveryOption;
import com.revo.product.entity.Product;
import com.revo.product.entity.ProductStatus;
import com.revo.product.repository.ProductRepository;
import com.revo.purchase.dto.PurchaseRequestResponse;
import com.revo.purchase.entity.DeliveryChoice;
import com.revo.purchase.entity.PurchaseRequest;
import com.revo.purchase.entity.PurchaseRequestStatus;
import com.revo.purchase.repository.PurchaseRequestRepository;
import com.revo.user.entity.User;
import com.revo.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PurchaseRequestService {

    private static final List<PurchaseRequestStatus> ACTIVE_STATUSES =
            List.of(PurchaseRequestStatus.PENDING, PurchaseRequestStatus.SELECTED);

    private final PurchaseRequestRepository requestRepository;
    private final ProductRepository productRepository;
    private final PurchaseRequestMapper mapper;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public PurchaseRequestService(PurchaseRequestRepository requestRepository,
                                  ProductRepository productRepository,
                                  PurchaseRequestMapper mapper,
                                  UserRepository userRepository,
                                  NotificationService notificationService) {
        this.requestRepository = requestRepository;
        this.productRepository = productRepository;
        this.mapper = mapper;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    /** requestedChoice may be null when the listing offers only one delivery method. */
    @Transactional
    public PurchaseRequestResponse create(UUID buyerId, UUID productId, DeliveryChoice requestedChoice) {
        // Lock the product row so a request can't race with a sale or removal
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        if (product.getStatus() == ProductStatus.REMOVED) {
            throw new ResourceNotFoundException("Product not found");
        }
        if (product.isOwnedBy(buyerId)) {
            throw new ConflictException("You cannot request your own listing");
        }
        if (product.getStatus() == ProductStatus.SOLD) {
            throw new ConflictException("This product has already been sold");
        }

        DeliveryChoice choice = resolveDeliveryChoice(product.getDeliveryOption(), requestedChoice);

        if (requestRepository.existsByProduct_IdAndBuyer_IdAndStatusIn(productId, buyerId, ACTIVE_STATUSES)) {
            throw new ConflictException("You already have an active request for this product");
        }

        User buyer = userRepository.findById(buyerId)
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));

        PurchaseRequest saved = requestRepository.save(new PurchaseRequest(product, buyer, choice));

        notificationService.create(
                product.getSeller(),
                NotificationType.PURCHASE_REQUEST_RECEIVED,
                buyer.getFullName() + " wants to buy \"" + product.getTitle() + "\"",
                product,
                saved);

        return mapper.toResponse(saved);
    }

    // ---------- Helpers ----------

    private DeliveryChoice resolveDeliveryChoice(DeliveryOption option, DeliveryChoice requested) {
        return switch (option) {
            case BOTH -> {
                if (requested == null) {
                    throw new BadRequestException(
                            "deliveryChoice is required because this listing offers both pickup and delivery");
                }
                yield requested;
            }
            case BUYER_PICKUP -> {
                if (requested != null && requested != DeliveryChoice.BUYER_PICKUP) {
                    throw new BadRequestException("This listing only offers buyer pickup");
                }
                yield DeliveryChoice.BUYER_PICKUP;
            }
            case SELLER_DELIVERY -> {
                if (requested != null && requested != DeliveryChoice.SELLER_DELIVERY) {
                    throw new BadRequestException("This listing only offers seller delivery");
                }
                yield DeliveryChoice.SELLER_DELIVERY;
            }
        };
    }


}