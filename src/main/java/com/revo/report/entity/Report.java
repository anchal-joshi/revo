package com.revo.report.entity;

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
@Table(name = "reports")
public class Report extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false, updatable = false)
    private User reporter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 40)
    private ReportReason reason;

    @Column(updatable = false, length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReportStatus status = ReportStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "admin_note", length = 1000)
    private String adminNote;

    protected Report() {
    }

    public Report(User reporter, Product product, ReportReason reason, String description) {
        this.reporter = reporter;
        this.product = product;
        this.reason = reason;
        this.description = description;
    }

    public void resolve(User admin, String note) {
        review(ReportStatus.RESOLVED, admin, note);
    }

    public void dismiss(User admin, String note) {
        review(ReportStatus.DISMISSED, admin, note);
    }

    private void review(ReportStatus newStatus, User admin, String note) {
        this.status = newStatus;
        this.reviewedBy = admin;
        this.reviewedAt = Instant.now();
        this.adminNote = note;
    }

    public User getReporter() { return reporter; }
    public Product getProduct() { return product; }
    public ReportReason getReason() { return reason; }
    public String getDescription() { return description; }
    public ReportStatus getStatus() { return status; }
    public User getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getAdminNote() { return adminNote; }
}