package com.snncoding.security.refresh.web.dto;

import jakarta.validation.constraints.NotBlank;

/** 03.01: a token to take apart. */
public record DecodeRequest(@NotBlank String token) {
}
