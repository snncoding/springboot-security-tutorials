package com.snncoding.security.refresh.token;

import com.snncoding.security.refresh.security.Roles;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * 03.03 Token Generation: turns a successful login into a signed access token.
 * <p>
 * The token carries everything a later request needs to be authorized: who ({@code sub}), what they may do
 * ({@code roles}), for whom the token is ({@code aud}), who issued it ({@code iss}), and until when it works
 * ({@code exp}). It carries nothing secret: anybody holding the token can read the payload (03.01).
 */
@Service
public class AccessTokenService {

    private static final Logger log = LoggerFactory.getLogger(AccessTokenService.class);

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;

    public AccessTokenService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Issues a token for an authenticated user: after a login, and since 04.01 after every refresh.
     *
     * @param sessionId 04.02: the login session (refresh token family) this access token belongs to, written as
     *                  the {@code sid} claim. Logout and "my sessions" (04.04, 04.05) read it from the token.
     */
    public AccessToken issue(Authentication authentication, String sessionId) {
        // JWT times are whole seconds (NumericDate). Truncating keeps exp - iat exactly the validity.
        Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(properties.accessTokenValidity());
        String tokenId = UUID.randomUUID().toString();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())                  // iss
                .subject(authentication.getName())             // sub
                .audience(List.of(properties.audience()))      // aud
                .issuedAt(now)                                 // iat
                .expiresAt(expiresAt)                          // exp
                .id(tokenId)                                   // jti
                .claim(BookshopClaims.ROLES, rolesOf(authentication))
                .claim(BookshopClaims.SESSION_ID, sessionId)   // sid (04.02)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();

        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        log.info("TOKEN issued: user={} jti={} sid={} expiresAt={}", authentication.getName(), tokenId, sessionId,
                expiresAt);
        return new AccessToken(value, tokenId, now, expiresAt);
    }

    /**
     * The roles of the user, without the prefix. Only roles go into the token: {@code FACTOR_PASSWORD}, which
     * Spring Security 7 adds to every password login, describes HOW this login happened, not what the user may
     * do (module 13 uses it for multi-factor authentication).
     */
    static List<String> rolesOf(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority != null && authority.startsWith(Roles.ROLE_PREFIX))
                .map(authority -> authority.substring(Roles.ROLE_PREFIX.length()))
                .sorted()
                .toList();
    }
}
