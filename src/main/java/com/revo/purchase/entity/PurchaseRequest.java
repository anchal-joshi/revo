package com.revo.purchase.entity;

import com.revo.common.entity.BaseEntity;
import com.revo.product.entity.Product;
import com.revo.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "purchase_requests")
public class PurchaseRequest extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false, updatable = false)
    private User buyer;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_choice", nullable = false, length = 30)
    private DeliveryChoice deliveryChoice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PurchaseRequestStatus status = PurchaseRequestStatus.PENDING;

    @Column(name = "selected_at")
    private Instant selectedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    protected PurchaseRequest() {
    }

    public PurchaseRequest(Product product, User buyer, DeliveryChoice deliveryChoice) {
        this.product = product;
        this.buyer = buyer;
        this.deliveryChoice = deliveryChoice;
    }

    // ---------- Transitions (the service decides whether each one is allowed) ----------

    public void select() {
        this.status = PurchaseRequestStatus.SELECTED;
        this.selectedAt = Instant.now();
    }

    public void reject() {
        close(PurchaseRequestStatus.REJECTED);
    }

    public void release() {
        close(PurchaseRequestStatus.RELEASED);
    }

    public void cancel() {
        close(PurchaseRequestStatus.CANCELLED);
    }

    private void close(PurchaseRequestStatus newStatus) {
        this.status = newStatus;
        this.closedAt = Instant.now();
    }

    public boolean isBuyer(java.util.UUID userId) {
        return buyer.getId().equals(userId);
    }

    public void complete() {
        close(PurchaseRequestStatus.COMPLETED);
    }

    public void closeAsSold() {
        close(PurchaseRequestStatus.CLOSED_SOLD);
    }

    // ---------- Getters ----------

    public Product getProduct() { return product; }
    public User getBuyer() { return buyer; }
    public DeliveryChoice getDeliveryChoice() { return deliveryChoice; }
    public PurchaseRequestStatus getStatus() { return status; }
    public Instant getSelectedAt() { return selectedAt; }
    public Instant getClosedAt() { return closedAt; }
}