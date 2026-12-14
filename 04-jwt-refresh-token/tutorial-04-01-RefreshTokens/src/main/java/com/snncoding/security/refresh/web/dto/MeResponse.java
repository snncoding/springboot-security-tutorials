package com.snncoding.security.refresh.web.dto;

import java.time.Instant;
import java.util.List;

/**
 * 03.07: who the caller is, read from the SecurityContext the JWT filter filled.
 * 04.02: plus the login session ({@code sid}) the access token belongs to.
 */
public record MeResponse(String username,
                         List<String> authorities,
                         String authenticationType,
                         String tokenId,
                         String sessionId,
                         Instant issuedAt,
                         Instant expiresAt) {
}
