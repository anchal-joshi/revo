package com.revo.review.entity;

import com.revo.common.entity.ImmutableEntity;
import com.revo.product.entity.Product;
import com.revo.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "reviews")
public class Review extends ImmutableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewer_id", nullable = false, updatable = false)
    private User reviewer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reviewee_id", nullable = false, updatable = false)
    private User reviewee;

    @Column(nullable = false, updatable = false)
    private short rating;

    @Column(updatable = false, length = 1000)
    private String comment;

    protected Review() {
    }

    public Review(Product product, User reviewer, User reviewee, short rating, String comment) {
        this.product = product;
        this.reviewer = reviewer;
        this.reviewee = reviewee;
        this.rating = rating;
        this.comment = comment;
    }

    public Product getProduct() { return product; }
    public User getReviewer() { return reviewer; }
    public User getReviewee() { return reviewee; }
    public short getRating() { return rating; }
    public String getComment() { return comment; }
}