package com.snncoding.security.refresh.token;

import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * The key, the encoder and the decoder of the access tokens.
 * <p>
 * 03.03 Token Generation: a {@link JwtEncoder} signs the claims with HMAC-SHA256 and one secret key.
 * <p>
 * 03.04 Validation: a {@link JwtDecoder} accepts a token only if
 * <ol>
 *   <li>it is a signed JWT with the algorithm HS256, and nothing else (no {@code "alg": "none"}, no HS512, no RS256);</li>
 *   <li>the signature matches our key;</li>
 *   <li>{@code exp} is present and not in the past, {@code nbf} is not in the future (03.08);</li>
 *   <li>{@code iss} is this API, {@code aud} contains the bookshop's clients, and {@code sub} is present;</li>
 *   <li>04.06: {@code jti} is present, so that the token can be put on the denylist.</li>
 * </ol>
 */
@Configuration
public class JwtConfig {

    /** HS256 needs a key of at least 256 bits (RFC 7518, section 3.2). */
    static final int MIN_SECRET_BYTES = 32;

    @Bean
    SecretKey jwtSigningKey(JwtProperties properties) {
        byte[] secret = Base64.getDecoder().decode(Objects.requireNonNull(properties.secret(),
                "bookshop.jwt.secret is missing"));
        if (secret.length < MIN_SECRET_BYTES) {
            // Fail at startup, not at the first login: a short key can be guessed by brute force offline.
            throw new IllegalStateException("bookshop.jwt.secret must be at least 256 bits (32 bytes) for HS256, "
                    + "but is " + secret.length * 8 + " bits");
        }
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    /** 03.03: signs tokens. HS256: the same key signs and verifies. */
    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSigningKey).algorithm(MacAlgorithm.HS256).build();
    }

    /** 03.04: verifies tokens. The algorithm is pinned to HS256; the token cannot choose it. */
    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSigningKey, JwtProperties properties, Clock clock) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(accessTokenValidator(properties, clock));
        return decoder;
    }

    /**
     * 03.04 and 03.08: the checks after the signature. Every validator adds its own error; the decoder throws a
     * {@code JwtValidationException} with all of them.
     */
    static OAuth2TokenValidator<Jwt> accessTokenValidator(JwtProperties properties, Clock clock) {
        // exp and nbf, with the allowed clock skew, against OUR clock (the tests move it).
        JwtTimestampValidator timestamps = new JwtTimestampValidator(properties.clockSkew());
        timestamps.setClock(clock);

        List<OAuth2TokenValidator<Jwt>> validators = List.of(
                // JwtTimestampValidator accepts a token WITHOUT exp. A token without exp would never expire.
                new JwtClaimValidator<Object>(JwtClaimNames.EXP, Objects::nonNull),
                timestamps,
                new JwtIssuerValidator(properties.issuer()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(properties.audience())),
                new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && !sub.isBlank()),
                // 04.06: the denylist finds a token by its jti. A token without one could never be revoked.
                new JwtClaimValidator<String>(JwtClaimNames.JTI, jti -> jti != null && !jti.isBlank()));
        return new DelegatingOAuth2TokenValidator<>(validators);
    }
}
