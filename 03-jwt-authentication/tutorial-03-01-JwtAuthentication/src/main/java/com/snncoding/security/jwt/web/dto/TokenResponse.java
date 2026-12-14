package com.snncoding.security.jwt.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * 03.05: the answer of a successful login. The field names follow the OAuth 2.0 token response
 * (RFC 6749, section 5.1), so standard clients understand it.
 *
 * @param accessToken the JWT
 * @param tokenType   always "Bearer": send it as {@code Authorization: Bearer <access_token>}
 * @param expiresIn   seconds until the token expires (03.08)
 * @param expiresAt   the same moment as a timestamp, for people reading the answer
 */
public record TokenResponse(@JsonProperty("access_token") String accessToken,
                            @JsonProperty("token_type") String tokenType,
                            @JsonProperty("expires_in") long expiresIn,
                            @JsonProperty("expires_at") Instant expiresAt) {
}
