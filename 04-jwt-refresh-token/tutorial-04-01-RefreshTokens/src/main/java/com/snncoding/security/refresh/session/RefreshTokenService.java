package com.snncoding.security.refresh.session;

import com.snncoding.security.refresh.denylist.AccessTokenDenylist;
import com.snncoding.security.refresh.session.InvalidRefreshTokenException.Reason;
import com.snncoding.security.refresh.token.AccessToken;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The life of a refresh token, from the login to the end of the session.
 * <ul>
 *   <li>04.01: a login starts a session and gets the first refresh token.</li>
 *   <li>04.02: only the hash of a token is stored; a token is found by hashing what the client sends.</li>
 *   <li>04.03: a token is exchanged once. The exchange marks it used; the caller then issues the next token
 *       into the same session. A used token that comes back revokes the whole session.</li>
 *   <li>04.04: a session can be revoked: one, or all of a user's.</li>
 *   <li>04.06: revoking a session puts its still-valid access tokens on the denylist.</li>
 * </ul>
 * {@code noRollbackFor}: when reuse is detected, the revocation must be SAVED although the method then throws.
 * With the default rule (roll back on every RuntimeException) the thief's session would stay alive.
 */
@Service
@Transactional(noRollbackFor = InvalidRefreshTokenException.class)
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    /** The User-Agent is stored for people, not for security: a short one is enough. */
    static final int CLIENT_MAX_LENGTH = 200;

    private final RefreshSessionRepository sessions;
    private final StoredRefreshTokenRepository tokens;
    private final AccessTokenDenylist denylist;
    private final RefreshProperties properties;
    private final Clock clock;

    public RefreshTokenService(RefreshSessionRepository sessions, StoredRefreshTokenRepository tokens,
                               AccessTokenDenylist denylist, RefreshProperties properties, Clock clock) {
        this.sessions = sessions;
        this.tokens = tokens;
        this.denylist = denylist;
        this.properties = properties;
        this.clock = clock;
    }

    /** 04.01: a successful login starts a new session that ends 30 days from now at the latest. */
    public RefreshSession startSession(String username, String client) {
        Instant now = now();
        RefreshSession session = new RefreshSession(UUID.randomUUID().toString(), username, shorten(client), now,
                now.plus(properties.sessionMaxLifetime()));
        sessions.save(session);
        log.info("SESSION started: user={} sid={} until={}", username, session.getId(), session.getExpiresAt());
        return session;
    }

    /**
     * 04.01 and 04.02: creates a refresh token for the session, together with the access token issued at the
     * same moment. Returns the token itself; the database keeps the hash.
     */
    public IssuedRefreshToken issue(RefreshSession session, AccessToken accessToken) {
        Instant now = now();
        String value = OpaqueTokens.generate();
        // 7 days, but never past the end of the session (04.03).
        Instant expiresAt = min(now.plus(properties.tokenValidity()), session.getExpiresAt());
        tokens.save(new StoredRefreshToken(session, OpaqueTokens.hash(value), now, expiresAt,
                accessToken.tokenId(), accessToken.expiresAt()));
        return new IssuedRefreshToken(value, session.getId(), expiresAt);
    }

    /**
     * 04.03 Rotation: accepts a refresh token exactly once.
     *
     * @return the session; the caller issues a new access token and a new refresh token into it
     * @throws InvalidRefreshTokenException when the token is unknown, expired, revoked or used before.
     *                                      A used token revokes the session first (reuse detection).
     */
    public RotatedRefreshToken exchange(String value) {
        Instant now = now();
        StoredRefreshToken token = tokens.findByTokenHash(OpaqueTokens.hash(value))
                .orElseThrow(() -> refused(Reason.UNKNOWN, null, "no refresh token with this hash"));
        RefreshSession session = token.getSession();

        if (session.isRevoked()) {
            throw refused(Reason.REVOKED, session, "session revoked: " + session.getRevokeReason());
        }
        if (token.isUsed()) {
            reuseDetected(session, token);
        }
        if (!now.isBefore(session.getExpiresAt())) {
            throw refused(Reason.SESSION_EXPIRED, session, "session ended at " + session.getExpiresAt());
        }
        if (token.isExpired(now)) {
            throw refused(Reason.EXPIRED, session, "token expired at " + token.getExpiresAt());
        }
        // Atomic: if a second request with the same token was faster, this one lost and is a reuse.
        if (tokens.markUsed(token.getId(), now) == 0) {
            reuseDetected(session, token);
        }
        RefreshSession current = sessions.findById(session.getId()).orElseThrow();
        current.touch(now);
        return new RotatedRefreshToken(current);
    }

    /**
     * 04.03: a token that was exchanged before comes back. Either a thief replays a copy, or the real client
     * comes back after the thief used the copy. The server cannot tell which one is the thief, so it ends the
     * session for both: the real user logs in again, the thief has nothing left.
     */
    private void reuseDetected(RefreshSession session, StoredRefreshToken token) {
        log.warn("REFRESH reuse detected: user={} sid={} token issued at {} was used at {}. Revoking the session.",
                session.getUsername(), session.getId(), token.getIssuedAt(), token.getUsedAt());
        revoke(session, RevocationReason.REUSE_DETECTED);
        throw new InvalidRefreshTokenException(Reason.REUSED, "refresh token reused");
    }

    /** 04.04 and 04.05: ends one session and denies its access tokens (04.06). */
    public void revoke(RefreshSession session, RevocationReason reason) {
        RefreshSession managed = sessions.findById(session.getId()).orElseThrow();
        if (managed.isRevoked()) {
            return;
        }
        Instant now = now();
        managed.revoke(reason, now);
        for (StoredRefreshToken token : tokens.findWithLiveAccessToken(managed.getId(), now)) {
            denylist.deny(token.getAccessTokenJti(), managed.getUsername(), token.getAccessTokenExpiresAt(), reason);
        }
        log.info("SESSION revoked: user={} sid={} reason={}", managed.getUsername(), managed.getId(), reason);
    }

    /** 04.04 and 04.05: ends every session of the user. Returns how many were still open. */
    public int revokeAll(String username, RevocationReason reason) {
        List<RefreshSession> open = sessions.findByUsernameAndRevokedAtIsNull(username);
        open.forEach(session -> revoke(session, reason));
        return open.size();
    }

    /** 04.05: the session of a refresh token, if the token is ours. Used by logout. */
    @Transactional(readOnly = true)
    public Optional<RefreshSession> sessionOf(String value) {
        return tokens.findByTokenHash(OpaqueTokens.hash(value)).map(StoredRefreshToken::getSession);
    }

    @Transactional(readOnly = true)
    public Optional<RefreshSession> session(String sessionId) {
        return sessions.findById(sessionId);
    }

    /** 04.04: the active sessions of a user, newest first. */
    @Transactional(readOnly = true)
    public List<RefreshSession> activeSessions(String username) {
        return sessions.findActive(username, now());
    }

    /** The cleanup job: deletes sessions (and their tokens) that ended longer than the retention ago. */
    public int purgeEnded() {
        return sessions.deleteEndedBefore(now().minus(properties.retention()));
    }

    private InvalidRefreshTokenException refused(Reason reason, RefreshSession session, String detail) {
        log.info("REFRESH refused: reason={} user={} sid={} detail={}", reason,
                session == null ? "-" : session.getUsername(), session == null ? "-" : session.getId(), detail);
        return new InvalidRefreshTokenException(reason, detail);
    }

    private Instant now() {
        // The database and the JSON answers use whole seconds, like the JWT times (03.08).
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }

    private static Instant min(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }

    static String shorten(String client) {
        if (client == null || client.isBlank()) {
            return null;
        }
        return client.length() <= CLIENT_MAX_LENGTH ? client : client.substring(0, CLIENT_MAX_LENGTH);
    }
}
