package com.snncoding.security.refresh.security;

import com.snncoding.security.refresh.token.BookshopClaims;
import java.util.Collection;
import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * 03.07 SecurityContext Integration: "this request is authenticated by this verified token".
 * <p>
 * The JWT filter puts one of these into the {@code SecurityContext}. From there everything works as in modules
 * 01 and 02: {@code hasRole(...)} reads the authorities, {@code @AuthenticationPrincipal} and
 * {@code Authentication#getName()} give the user name, events and logs name the user.
 * <ul>
 *   <li>principal: the user name (the {@code sub} claim)</li>
 *   <li>credentials: the token itself</li>
 *   <li>authorities: one {@code ROLE_} authority per entry of the {@code roles} claim</li>
 *   <li>{@link #getToken()}: the verified {@link Jwt}, for the claims ({@code jti}, {@code exp}, ...)</li>
 * </ul>
 */
public class JwtAuthentication extends AbstractAuthenticationToken {

    private final Jwt token;

    private JwtAuthentication(Jwt token, Collection<? extends GrantedAuthority> authorities) {
        super(authorities);
        this.token = token;
        // Only ever created from a VERIFIED token (see JwtAuthenticationFilter).
        setAuthenticated(true);
    }

    /** Builds the authentication from a token that {@code AccessTokenVerifier} has verified. */
    public static JwtAuthentication of(Jwt verifiedToken) {
        return new JwtAuthentication(verifiedToken, authoritiesOf(verifiedToken));
    }

    /** {@code "roles": ["USER", "ADMIN"]} becomes {@code ROLE_USER, ROLE_ADMIN}. No roles claim, no roles. */
    static List<GrantedAuthority> authoritiesOf(Jwt token) {
        List<String> roles = token.hasClaim(BookshopClaims.ROLES)
                ? token.getClaimAsStringList(BookshopClaims.ROLES)
                : List.of();
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(Roles.ROLE_PREFIX + role))
                .toList();
    }

    /** The user name, from {@code sub}. */
    @Override
    public Object getPrincipal() {
        return token.getSubject();
    }

    /** The token. Like a password, it is never logged and never sent back. */
    @Override
    public Object getCredentials() {
        return token.getTokenValue();
    }

    public Jwt getToken() {
        return token;
    }

    /** 04.02: the login session of this token (the {@code sid} claim). */
    public String getSessionId() {
        return token.getClaimAsString(BookshopClaims.SESSION_ID);
    }

    @Override
    public String getName() {
        return token.getSubject();
    }
}
