package com.snncoding.security.refresh.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 04.02 Persistence: one login on one device, one row of {@code refresh_session}.
 * <p>
 * A session starts at {@code POST /api/auth/login} and holds every refresh token that rotation (04.03) creates
 * from it: in OAuth terms a "token family". It ends in one of three ways:
 * <ul>
 *   <li>it reaches {@link #getExpiresAt()} (30 days after the login),</li>
 *   <li>it is revoked: logout, revocation, reuse detection ({@link #getRevokeReason()}),</li>
 *   <li>its last refresh token expires unused (7 days without the app being opened).</li>
 * </ul>
 * The access tokens of the session carry its id in the {@code sid} claim.
 */
@Entity
@Table(name = "refresh_session")
public class RefreshSession {

    @Id
    private String id;

    @Column(nullable = false, length = 50)
    private String username;

    /** The User-Agent of the login, shortened: "which device is this?" in the session list. */
    @Column(length = 200)
    private String client;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "last_used_at", nullable = false)
    private Instant lastUsedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "revoke_reason", length = 30)
    private RevocationReason revokeReason;

    protected RefreshSession() {
        // for JPA
    }

    public RefreshSession(String id, String username, String client, Instant createdAt, Instant expiresAt) {
        this.id = id;
        this.username = username;
        this.client = client;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.lastUsedAt = createdAt;
    }

    /** Active: not revoked and not past its absolute end. */
    public boolean isActive(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    /** Ends the session. A second revocation keeps the first reason: it tells what really happened. */
    void revoke(RevocationReason reason, Instant now) {
        if (revokedAt == null) {
            this.revokedAt = now;
            this.revokeReason = reason;
        }
    }

    void touch(Instant now) {
        this.lastUsedAt = now;
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getClient() {
        return client;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public RevocationReason getRevokeReason() {
        return revokeReason;
    }
}
