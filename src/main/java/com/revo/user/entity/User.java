package com.revo.user.entity;

import com.revo.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(nullable = false, length = 100)
    private String district;

    @Column(nullable = false, length = 120)
    private String municipality;

    @Column(length = 500)
    private String bio;

    @Column(name = "profile_image_url")
    private String profileImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role = UserRole.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "deletion_requested_at")
    private Instant deletionRequestedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "profile_image_storage_key", length = 500)
    private String profileImageStorageKey;

    @Column(name = "status_reason", length = 500)
    private String statusReason;

    @Column(name = "status_changed_at")
    private Instant statusChangedAt;

    @Column(name = "status_changed_by")
    private UUID statusChangedBy;

    @Column(name = "deleted_email_hash", length = 64)
    private String deletedEmailHash;

    protected User() {
        // required by JPA
    }

    public User(String fullName, String email, String passwordHash, String phone,
                String district, String municipality, String bio) {
        this.fullName = fullName;
        this.email = email.toLowerCase();
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.district = district;
        this.municipality = municipality;
        this.bio = bio;
        // role, status and emailVerified keep their safe defaults
    }

    // ---------- Domain behaviour ----------

    public void markEmailVerified() {
        this.emailVerified = true;
        this.emailVerifiedAt = Instant.now();
    }

    public boolean canLogin() {
        return emailVerified && status == UserStatus.ACTIVE;
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
    }

    public void updateProfile(String fullName, String phone, String district,
                              String municipality, String bio) {
        this.fullName = fullName;
        this.phone = phone;
        this.district = district;
        this.municipality = municipality;
        this.bio = bio;
    }

    public void changeProfileImage(String url, String storageKey) {
        this.profileImageUrl = url;
        this.profileImageStorageKey = storageKey;
    }

    public void suspend(UUID adminId, String reason) {
        this.status = UserStatus.SUSPENDED;
        this.statusReason = reason;
        this.statusChangedAt = Instant.now();
        this.statusChangedBy = adminId;
    }

    /** note is optional and replaces the reason of the previous status change. */
    public void reactivate(UUID adminId, String note) {
        this.status = UserStatus.ACTIVE;
        this.statusReason = note;
        this.statusChangedAt = Instant.now();
        this.statusChangedBy = adminId;
    }
    // ---------- Getters ----------

    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getPhone() { return phone; }
    public String getDistrict() { return district; }
    public String getMunicipality() { return municipality; }
    public String getBio() { return bio; }
    public String getProfileImageUrl() { return profileImageUrl; }
    public UserRole getRole() { return role; }
    public UserStatus getStatus() { return status; }
    public boolean isEmailVerified() { return emailVerified; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public Instant getDeletionRequestedAt() { return deletionRequestedAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public String getProfileImageStorageKey() { return profileImageStorageKey; }
    public String getStatusReason() { return statusReason; }
    public Instant getStatusChangedAt() { return statusChangedAt; }
    public UUID getStatusChangedBy() { return statusChangedBy; }

    public void anonymizeAfterDeletion(String placeholderEmail, String unusablePasswordHash, String emailHash) {
        Instant now = Instant.now();
        this.fullName = "Deleted user";
        this.email = placeholderEmail;
        this.passwordHash = unusablePasswordHash;
        this.phone = "Deleted";
        this.district = "Deleted";
        this.municipality = "Deleted";
        this.bio = null;
        this.profileImageUrl = null;
        this.profileImageStorageKey = null;
        this.status = UserStatus.DELETED;
        this.deletionRequestedAt = now;
        this.deletedAt = now;
        this.deletedEmailHash = emailHash;
        this.statusReason = null;
        this.statusChangedAt = null;
        this.statusChangedBy = null;
    }
}