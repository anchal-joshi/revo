package com.revo.user.entity;

import com.revo.common.entity.ImmutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "custom_interests")
public class CustomInterest extends ImmutableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "interest_name", nullable = false, length = 100)
    private String interestName;

    protected CustomInterest() {
    }

    public CustomInterest(User user, String interestName) {
        this.user = user;
        this.interestName = interestName;
    }

    public User getUser() { return user; }
    public String getInterestName() { return interestName; }
}