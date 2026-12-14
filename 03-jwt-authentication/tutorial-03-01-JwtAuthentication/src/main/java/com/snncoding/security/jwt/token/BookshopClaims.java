package com.snncoding.security.jwt.token;

/**
 * 03.02 Claims: the names of the claims this application writes and reads.
 * <p>
 * The registered claims ({@code iss}, {@code sub}, {@code aud}, {@code iat}, {@code exp}, {@code jti}) are
 * defined by RFC 7519; Spring has them in {@code JwtClaimNames}. The one private claim of the bookshop is here.
 */
public final class BookshopClaims {

    private BookshopClaims() {
    }

    /** The roles of the user, without the {@code ROLE_} prefix: {@code ["USER", "ADMIN"]}. */
    public static final String ROLES = "roles";
}
