package com.snncoding.security.refresh.token;

import java.time.Instant;

/**
 * 03.03: a freshly issued access token and the facts the login answer needs.
 *
 * @param value     the compact JWT: {@code header.payload.signature}
 * @param tokenId   the {@code jti} claim, a random id. It names the token in logs without showing the token.
 * @param issuedAt  the {@code iat} claim
 * @param expiresAt the {@code exp} claim
 */
public record AccessToken(String value, String tokenId, Instant issuedAt, Instant expiresAt) {
}
