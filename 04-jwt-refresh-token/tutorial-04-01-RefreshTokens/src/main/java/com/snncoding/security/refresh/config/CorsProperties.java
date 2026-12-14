package com.snncoding.security.refresh.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 03.10: which browser applications may call the API ({@code bookshop.cors.*} in application.properties).
 *
 * @param allowedOrigins the exact origins of the browser clients, for example {@code http://localhost:5173}.
 *                       Never {@code *} for an API with a login (module 16).
 * @param maxAge         how long a browser may cache the answer to a preflight request
 */
@ConfigurationProperties("bookshop.cors")
public record CorsProperties(List<String> allowedOrigins, Duration maxAge) {
}
