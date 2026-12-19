package com.revo.product.entity;

import com.revo.common.entity.ImmutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_images")
public class ProductImage extends ImmutableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Column(name = "image_url", nullable = false, columnDefinition = "text")
    private String imageUrl;

    @Column(name = "storage_key", length = 500)
    private String storageKey;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected ProductImage() {
    }

    public ProductImage(Product product, String imageUrl, String storageKey, int displayOrder) {
        this.product = product;
        this.imageUrl = imageUrl;
        this.storageKey = storageKey;
        this.displayOrder = displayOrder;
    }

    public Product getProduct() { return product; }
    public String getImageUrl() { return imageUrl; }
    public String getStorageKey() { return storageKey; }
    public int getDisplayOrder() { return displayOrder; }
}