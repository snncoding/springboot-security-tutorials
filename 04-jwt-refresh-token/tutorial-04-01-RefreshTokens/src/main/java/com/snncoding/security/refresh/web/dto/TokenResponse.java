package com.snncoding.security.refresh.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.snncoding.security.refresh.auth.TokenPair;
import java.time.Duration;
import java.time.Instant;

/**
 * The answer of a successful login and of every refresh. The field names follow the OAuth 2.0 token response
 * (RFC 6749, section 5.1), so standard clients understand it.
 *
 * @param accessToken           the JWT for the API (since 03.05)
 * @param tokenType             always "Bearer": send it as {@code Authorization: Bearer <access_token>}
 * @param expiresIn             seconds until the access token expires (900)
 * @param expiresAt             the same moment as a timestamp, for people reading the answer
 * @param refreshToken          04.01: the opaque token for {@code POST /api/auth/refresh}. Never sent to the API
 *                              in an Authorization header, never put into a URL.
 * @param refreshTokenExpiresIn 04.01: seconds until the refresh token expires (7 days, or less near the end of
 *                              the session). Not part of RFC 6749, but common; it tells the client when the user
 *                              will have to log in again.
 */
public record TokenResponse(@JsonProperty("access_token") String accessToken,
                            @JsonProperty("token_type") String tokenType,
                            @JsonProperty("expires_in") long expiresIn,
                            @JsonProperty("expires_at") Instant expiresAt,
                            @JsonProperty("refresh_token") String refreshToken,
                            @JsonProperty("refresh_token_expires_in") long refreshTokenExpiresIn) {

    public static TokenResponse of(TokenPair pair) {
        Instant issuedAt = pair.accessToken().issuedAt();
        return new TokenResponse(
                pair.accessToken().value(),
                "Bearer",
                Duration.between(issuedAt, pair.accessToken().expiresAt()).toSeconds(),
                pair.accessToken().expiresAt(),
                pair.refreshToken().value(),
                Duration.between(issuedAt, pair.refreshToken().expiresAt()).toSeconds());
    }
}
