package com.snncoding.security.refresh.web.dto;

import com.snncoding.security.refresh.session.RefreshSession;
import java.time.Instant;

/**
 * 04.04: one active login session, as the user sees it in "where am I logged in?". Never a token, never a hash.
 *
 * @param id         the session id, the {@code sid} claim of its access tokens
 * @param client     the User-Agent of the login, to recognise the device
 * @param current    true for the session of the access token that asks
 */
public record SessionResponse(String id, String client, Instant createdAt, Instant lastUsedAt, Instant expiresAt,
                              boolean current) {

    public static SessionResponse of(RefreshSession session, String currentSessionId) {
        return new SessionResponse(session.getId(), session.getClient(), session.getCreatedAt(),
                session.getLastUsedAt(), session.getExpiresAt(), session.getId().equals(currentSessionId));
    }
}
