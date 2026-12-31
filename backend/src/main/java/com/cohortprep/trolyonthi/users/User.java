package com.cohortprep.trolyonthi.users;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@org.hibernate.annotations.DynamicUpdate
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @jakarta.persistence.Embedded
    private com.cohortprep.trolyonthi.account.Acceptance acceptance;

    public com.cohortprep.trolyonthi.account.Acceptance acceptance() { return acceptance; }
    public void accept(com.cohortprep.trolyonthi.account.Acceptance value) { acceptance = value; }

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "role", nullable = false, length = 32)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 32)
    private UserStatus status;

    private long sessionVersion;

    public long getSessionVersion() { return sessionVersion; }

    @Column(name = "lock_reason", length = 500)
    private String lockReason;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
    }

    public User(String email, String displayName, String passwordHash, UserRole role, UserStatus status) {
        this(email, displayName, passwordHash, role, status, false, null);
    }

    public User(
            String email,
            String displayName,
            String passwordHash,
            UserRole role,
            UserStatus status,
            boolean emailVerified
    ) {
        this(email, displayName, passwordHash, role, status, emailVerified, null);
    }

    public User(
            String email,
            String displayName,
            String passwordHash,
            UserRole role,
            UserStatus status,
            boolean emailVerified,
            String avatarUrl
    ) {
        this.email = email;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.role = role;
        this.status = status;
        this.emailVerified = emailVerified;
        this.emailVerifiedAt = emailVerified ? Instant.now() : null;
        this.avatarUrl = sanitizeAvatarUrl(avatarUrl);
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean hasPassword() {
        return passwordHash != null && !passwordHash.isBlank();
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void updateAvatarUrlIfEmpty(String candidateUrl) {
        if ((this.avatarUrl == null || this.avatarUrl.isBlank()) && candidateUrl != null) {
            this.avatarUrl = sanitizeAvatarUrl(candidateUrl);
        }
    }

    public UserRole getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public String getLockReason() {
        return lockReason;
    }

    public void updateStatus(UserStatus status, String lockReason) {
        if (status == UserStatus.DISABLED) sessionVersion++;
        this.status = status;
        this.lockReason = status == UserStatus.DISABLED && lockReason != null && !lockReason.isBlank()
                ? lockReason.strip() : null;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public void markEmailVerified() {
        this.emailVerified = true;
        if (this.emailVerifiedAt == null) {
            this.emailVerifiedAt = Instant.now();
        }
    }

    public void updatePasswordHash(String passwordHash) {
        sessionVersion++;
        this.passwordHash = passwordHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    private static String sanitizeAvatarUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String trimmed = url.trim();
        if (!(trimmed.startsWith("https://") || trimmed.startsWith("http://"))) {
            return null;
        }
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }
}
