package com.cohortprep.trolyonthi.auth.oauth;

import com.cohortprep.trolyonthi.users.AuthProviderType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "oauth_authorization_requests")
public class OAuthAuthorizationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @jakarta.persistence.Embedded
    private com.cohortprep.trolyonthi.account.Acceptance acceptance;

    public com.cohortprep.trolyonthi.account.Acceptance acceptance() { return acceptance; }
    public void accept(com.cohortprep.trolyonthi.account.Acceptance value) { acceptance = value; }

    @Column(name = "state_hash", nullable = false, unique = true, length = 64)
    private String stateHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "provider", nullable = false, length = 32)
    private AuthProviderType provider;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "mode", nullable = false, length = 16)
    private OAuthMode mode;

    @Column(name = "nonce", nullable = false, length = 128)
    private String nonce;

    @Column(name = "code_verifier", nullable = false, length = 128)
    private String codeVerifier;

    @Column(name = "initiating_user_id")
    private Long initiatingUserId;

    @Column(name = "return_path", nullable = false, length = 255)
    private String returnPath;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OAuthAuthorizationRequest() {
    }

    public OAuthAuthorizationRequest(
            String stateHash,
            AuthProviderType provider,
            OAuthMode mode,
            String nonce,
            String codeVerifier,
            Long initiatingUserId,
            String returnPath,
            Instant expiresAt,
            Instant createdAt
    ) {
        this.stateHash = stateHash;
        this.provider = provider;
        this.mode = mode;
        this.nonce = nonce;
        this.codeVerifier = codeVerifier;
        this.initiatingUserId = initiatingUserId;
        this.returnPath = returnPath;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getStateHash() {
        return stateHash;
    }

    public AuthProviderType getProvider() {
        return provider;
    }

    public OAuthMode getMode() {
        return mode;
    }

    public String getNonce() {
        return nonce;
    }

    public String getCodeVerifier() {
        return codeVerifier;
    }

    public Long getInitiatingUserId() {
        return initiatingUserId;
    }

    public String getReturnPath() {
        return returnPath;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public boolean isConsumed() {
        return consumedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void markConsumed(Instant now) {
        this.consumedAt = now;
    }
}
