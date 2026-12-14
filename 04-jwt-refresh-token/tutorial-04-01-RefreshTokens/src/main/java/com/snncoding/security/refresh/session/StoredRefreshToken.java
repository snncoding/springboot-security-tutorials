package com.snncoding.security.refresh.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 04.02 Persistence: what the server remembers about ONE refresh token, one row of {@code refresh_token}.
 * <p>
 * Never the token itself: only its SHA-256 hash ({@link OpaqueTokens#hash(String)}). Somebody who reads this
 * table (a backup, a support query, an SQL injection) learns nothing that lets them refresh.
 * <p>
 * 04.03 Rotation: a token can be exchanged exactly once. {@link #getUsedAt()} records that moment; a token that
 * comes back after it was used is a stolen copy (or the original, after the thief used the copy).
 * <p>
 * 04.06: the id and expiry of the access token issued together with this refresh token, so that ending the
 * session can put that access token on the denylist.
 */
@Entity
@Table(name = "refresh_token")
public class StoredRefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private RefreshSession session;

    @Column(name = "token_hash", nullable = false, length = 64, columnDefinition = "char(64)")
    private String tokenHash;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "access_token_jti", nullable = false, length = 36)
    private String accessTokenJti;

    @Column(name = "access_token_expires_at", nullable = false)
    private Instant accessTokenExpiresAt;

    protected StoredRefreshToken() {
        // for JPA
    }

    public StoredRefreshToken(RefreshSession session, String tokenHash, Instant issuedAt, Instant expiresAt,
                              String accessTokenJti, Instant accessTokenExpiresAt) {
        this.session = session;
        this.tokenHash = tokenHash;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
        this.accessTokenJti = accessTokenJti;
        this.accessTokenExpiresAt = accessTokenExpiresAt;
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public Long getId() {
        return id;
    }

    public RefreshSession getSession() {
        return session;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public String getAccessTokenJti() {
        return accessTokenJti;
    }

    public Instant getAccessTokenExpiresAt() {
        return accessTokenExpiresAt;
    }
}
