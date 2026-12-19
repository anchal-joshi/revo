package com.revo.cart.entity;

import com.revo.common.entity.ImmutableEntity;
import com.revo.product.entity.Product;
import com.revo.user.entity.User;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "cart_items")
public class CartItem extends ImmutableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    protected CartItem() {
    }

    public CartItem(User user, Product product) {
        this.user = user;
        this.product = product;
    }

    public User getUser() { return user; }
    public Product getProduct() { return product; }
}