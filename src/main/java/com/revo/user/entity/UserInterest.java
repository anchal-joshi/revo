package com.revo.user.entity;

import com.revo.category.entity.Category;
import com.revo.common.entity.ImmutableEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_interests")
public class UserInterest extends ImmutableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false, updatable = false)
    private Category category;

    protected UserInterest() {
    }

    public UserInterest(User user, Category category) {
        this.user = user;
        this.category = category;
    }

    public User getUser() { return user; }
    public Category getCategory() { return category; }
}