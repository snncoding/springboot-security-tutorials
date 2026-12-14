package com.snncoding.security.refresh.token;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The token settings ({@code bookshop.jwt.*} in application.properties).
 *
 * @param issuer              03.02: the {@code iss} claim. Who issued the token: this API.
 * @param audience            03.02: the {@code aud} claim. Who the token is for: the bookshop's clients.
 * @param secret              03.03: the signing key, Base64, at least 256 bits (32 bytes) for HS256.
 *                            Comes from the environment variable {@code BOOKSHOP_JWT_SECRET} in production.
 * @param accessTokenValidity 03.08: how long an access token works after it was issued.
 * @param clockSkew           03.08: how much the clocks of two servers may differ. A token is still accepted
 *                            for this long after {@code exp}.
 */
@ConfigurationProperties("bookshop.jwt")
public record JwtProperties(String issuer,
                            String audience,
                            String secret,
                            Duration accessTokenValidity,
                            Duration clockSkew) {
}
