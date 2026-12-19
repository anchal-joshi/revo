package com.revo.messaging.entity;

import com.revo.common.entity.BaseEntity;
import com.revo.purchase.entity.PurchaseRequest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "conversations")
public class Conversation extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_request_id", nullable = false, updatable = false, unique = true)
    private PurchaseRequest purchaseRequest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConversationStatus status = ConversationStatus.ACTIVE;

    protected Conversation() {
    }

    public Conversation(PurchaseRequest purchaseRequest) {
        this.purchaseRequest = purchaseRequest;
    }

    public void markReadOnly() {
        this.status = ConversationStatus.READ_ONLY;
    }

    public PurchaseRequest getPurchaseRequest() { return purchaseRequest; }
    public ConversationStatus getStatus() { return status; }
}