package com.snncoding.security.refresh.web.dto;

import jakarta.validation.constraints.NotBlank;

/** 03.05: the body of {@code POST /api/auth/login}. */
public record LoginRequest(@NotBlank String username, @NotBlank String password) {
}
