package com.snncoding.security.refresh.session;

import java.time.Instant;

/**
 * A refresh token that was just created. The only moment the server holds the token itself: it goes into the
 * response, and only its hash goes into the database.
 *
 * @param value     the token for the client
 * @param sessionId the session (token family) it belongs to
 * @param expiresAt when it stops working, never later than the end of its session
 */
public record IssuedRefreshToken(String value, String sessionId, Instant expiresAt) {
}
