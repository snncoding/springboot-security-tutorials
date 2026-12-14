package com.snncoding.security.refresh.token;

/**
 * 03.02 Claims: the names of the claims this application writes and reads.
 * <p>
 * The registered claims ({@code iss}, {@code sub}, {@code aud}, {@code iat}, {@code exp}, {@code jti}) are
 * defined by RFC 7519; Spring has them in {@code JwtClaimNames}. The private claims of the bookshop are here.
 */
public final class BookshopClaims {

    private BookshopClaims() {
    }

    /** The roles of the user, without the {@code ROLE_} prefix: {@code ["USER", "ADMIN"]}. */
    public static final String ROLES = "roles";

    /**
     * 04.02: the id of the login session (refresh token family) the token belongs to. The name comes from
     * OpenID Connect ("sid", session id). Logout, the session list and the denylist use it.
     */
    public static final String SESSION_ID = "sid";
}
