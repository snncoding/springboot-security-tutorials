package com.snncoding.security.refresh.denylist;

import com.snncoding.security.refresh.session.RevocationReason;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 04.06 Blacklist: one revoked access token, one row of {@code access_token_denylist}.
 * <p>
 * Only the token's id ({@code jti}) and its own expiry. The row is needed until {@link #getExpiresAt()}: after
 * that the token is refused anyway (03.08), and the cleanup job deletes the row.
 */
@Entity
@Table(name = "access_token_denylist")
public class DeniedAccessToken {

    @Id
    @Column(length = 36)
    private String jti;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RevocationReason reason;

    @Column(name = "denied_at", nullable = false)
    private Instant deniedAt;

    protected DeniedAccessToken() {
        // for JPA
    }

    public DeniedAccessToken(String jti, String username, Instant expiresAt, RevocationReason reason,
                             Instant deniedAt) {
        this.jti = jti;
        this.username = username;
        this.expiresAt = expiresAt;
        this.reason = reason;
        this.deniedAt = deniedAt;
    }

    public String getJti() {
        return jti;
    }

    public String getUsername() {
        return username;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public RevocationReason getReason() {
        return reason;
    }

    public Instant getDeniedAt() {
        return deniedAt;
    }
}
