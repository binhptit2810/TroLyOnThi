package com.cohortprep.trolyonthi.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "pending_registrations")
public class PendingRegistration {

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

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "otp_hash", nullable = false, length = 255)
    private String otpHash;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "last_sent_at", nullable = false)
    private Instant lastSentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PendingRegistration() {
    }

    public PendingRegistration(
            String email,
            String displayName,
            String passwordHash,
            String otpHash,
            int maxAttempts,
            Instant expiresAt,
            Instant now
    ) {
        this.email = email;
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.otpHash = otpHash;
        this.attempts = 0;
        this.maxAttempts = maxAttempts;
        this.expiresAt = expiresAt;
        this.lastSentAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.lastSentAt == null) {
            this.lastSentAt = now;
        }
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

    public String getOtpHash() {
        return otpHash;
    }

    public int getAttempts() {
        return attempts;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getLastSentAt() {
        return lastSentAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void incrementAttempts() {
        this.attempts += 1;
    }

    public void refreshRegistration(
            String displayName,
            String passwordHash,
            String otpHash,
            int maxAttempts,
            Instant expiresAt,
            Instant now
    ) {
        this.displayName = displayName;
        this.passwordHash = passwordHash;
        this.otpHash = otpHash;
        this.attempts = 0;
        this.maxAttempts = maxAttempts;
        this.expiresAt = expiresAt;
        this.lastSentAt = now;
        this.updatedAt = now;
    }

    public void refreshOtp(String otpHash, int maxAttempts, Instant expiresAt, Instant now) {
        this.otpHash = otpHash;
        this.attempts = 0;
        this.maxAttempts = maxAttempts;
        this.expiresAt = expiresAt;
        this.lastSentAt = now;
        this.updatedAt = now;
    }
}
