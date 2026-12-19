package com.revo.product.entity;

import com.revo.category.entity.Category;
import com.revo.common.entity.BaseEntity;
import com.revo.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "products")
public class Product extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false, updatable = false)
    private User seller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition", nullable = false, length = 30)
    private ProductCondition condition;

    @Column(nullable = false, length = 100)
    private String district;

    @Column(nullable = false, length = 120)
    private String municipality;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_option", nullable = false, length = 30)
    private DeliveryOption deliveryOption;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status = ProductStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sold_to_user_id")
    private User soldTo;

    @Column(name = "sold_at")
    private Instant soldAt;

    @Column(name = "removed_at")
    private Instant removedAt;

    protected Product() {
    }

    public Product(User seller, Category category, String title, String description, BigDecimal price,
                   ProductCondition condition, String district, String municipality,
                   DeliveryOption deliveryOption) {
        this.seller = seller;
        this.category = category;
        this.title = title;
        this.description = description;
        this.price = price;
        this.condition = condition;
        this.district = district;
        this.municipality = municipality;
        this.deliveryOption = deliveryOption;
        // status keeps its AVAILABLE default
    }

    // ---------- Domain behaviour ----------

    public void updateDetails(Category category, String title, String description, BigDecimal price,
                              ProductCondition condition, String district, String municipality,
                              DeliveryOption deliveryOption) {
        this.category = category;
        this.title = title;
        this.description = description;
        this.price = price;
        this.condition = condition;
        this.district = district;
        this.municipality = municipality;
        this.deliveryOption = deliveryOption;
    }

    public void markRemoved() {
        this.status = ProductStatus.REMOVED;
        this.removedAt = Instant.now();
    }

    public boolean isAvailable() {
        return status == ProductStatus.AVAILABLE;
    }

    public boolean isOwnedBy(UUID userId) {
        return seller.getId().equals(userId);
    }

    public void markSold(User buyer) {
        this.status = ProductStatus.SOLD;
        this.soldTo = buyer;
        this.soldAt = Instant.now();
    }

    // ---------- Getters ----------

    public User getSeller() { return seller; }
    public Category getCategory() { return category; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public ProductCondition getCondition() { return condition; }
    public String getDistrict() { return district; }
    public String getMunicipality() { return municipality; }
    public DeliveryOption getDeliveryOption() { return deliveryOption; }
    public ProductStatus getStatus() { return status; }
    public User getSoldTo() { return soldTo; }
    public Instant getSoldAt() { return soldAt; }
    public Instant getRemovedAt() { return removedAt; }
}