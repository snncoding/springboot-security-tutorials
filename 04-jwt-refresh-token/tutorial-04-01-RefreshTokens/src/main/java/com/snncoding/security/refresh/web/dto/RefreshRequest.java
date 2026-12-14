package com.snncoding.security.refresh.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

/**
 * 04.01: the body of {@code POST /api/auth/refresh} and {@code POST /api/auth/logout}. The refresh token travels
 * in the body of a POST: never in a URL, where logs and browser histories would keep it.
 */
public record RefreshRequest(@NotBlank @JsonProperty("refresh_token") String refreshToken) {
}
