package com.snncoding.security.refresh.denylist;

import com.snncoding.security.refresh.session.RevocationReason;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 04.06 Blacklist: the access tokens that must stop working before their {@code exp}.
 * <p>
 * Module 03 made the access token stateless: the server trusts its signature and asks nobody. That is why a
 * logout could not stop it. The denylist adds back exactly one question per request: "has this {@code jti} been
 * revoked?". It stays small: a token is listed only between its revocation and its expiry, at most 15 minutes.
 * <p>
 * The {@code AccessTokenVerifier} asks {@link #isDenied(String)} after the signature and the claims were
 * checked, so a forged token never costs a database query.
 */
@Service
public class AccessTokenDenylist {

    private static final Logger log = LoggerFactory.getLogger(AccessTokenDenylist.class);

    private final DeniedAccessTokenRepository denied;
    private final Clock clock;

    public AccessTokenDenylist(DeniedAccessTokenRepository denied, Clock clock) {
        this.denied = denied;
        this.clock = clock;
    }

    /** Refuses the token from now on. An expired token is not listed: it is refused anyway. */
    @Transactional
    public void deny(String jti, String username, Instant expiresAt, RevocationReason reason) {
        Instant now = clock.instant();
        if (!expiresAt.isAfter(now) || denied.existsById(jti)) {
            return;
        }
        denied.save(new DeniedAccessToken(jti, username, expiresAt, reason, now));
        log.info("TOKEN denylisted: user={} jti={} reason={} until={}", username, jti, reason, expiresAt);
    }

    @Transactional(readOnly = true)
    public boolean isDenied(String jti) {
        return jti != null && denied.existsById(jti);
    }

    /** The cleanup job: rows whose token has expired. */
    @Transactional
    public int purgeExpired() {
        return denied.deleteExpired(clock.instant());
    }
}
