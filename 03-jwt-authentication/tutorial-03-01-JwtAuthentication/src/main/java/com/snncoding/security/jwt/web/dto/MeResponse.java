package com.snncoding.security.jwt.web.dto;

import java.time.Instant;
import java.util.List;

/**
 * 03.07: who the caller is, read from the SecurityContext the JWT filter filled.
 */
public record MeResponse(String username,
                         List<String> authorities,
                         String authenticationType,
                         String tokenId,
                         Instant issuedAt,
                         Instant expiresAt) {
}
