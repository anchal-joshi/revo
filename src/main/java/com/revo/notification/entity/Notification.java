package com.revo.notification.entity;

import com.revo.common.entity.ImmutableEntity;
import com.revo.product.entity.Product;
import com.revo.purchase.entity.PurchaseRequest;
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
@Table(name = "notifications")
public class Notification extends ImmutableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 50)
    private NotificationType type;

    @Column(nullable = false, updatable = false, length = 500)
    private String message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "related_product_id", updatable = false)
    private Product relatedProduct;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "related_request_id", updatable = false)
    private PurchaseRequest relatedRequest;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(User user, NotificationType type, String message,
                        Product relatedProduct, PurchaseRequest relatedRequest) {
        this.user = user;
        this.type = type;
        this.message = message;
        this.relatedProduct = relatedProduct;
        this.relatedRequest = relatedRequest;
    }

    public void markRead() {
        if (!read) {
            this.read = true;
            this.readAt = Instant.now();
        }
    }

    public User getUser() { return user; }
    public NotificationType getType() { return type; }
    public String getMessage() { return message; }
    public Product getRelatedProduct() { return relatedProduct; }
    public PurchaseRequest getRelatedRequest() { return relatedRequest; }
    public boolean isRead() { return read; }
    public Instant getReadAt() { return readAt; }
}