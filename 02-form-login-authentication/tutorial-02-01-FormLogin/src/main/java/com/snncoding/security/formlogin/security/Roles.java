package com.snncoding.security.formlogin.security;

/**
 * Every role of the application, in one place (since 01.09).
 * <p>
 * In code a role is written without the prefix ({@code hasRole("ADMIN")}); in the database it is stored in
 * full ({@code ROLE_ADMIN}), because the database holds authorities.
 */
public final class Roles {

    private Roles() {
    }

    /** Customers. Every registered user gets this role (02.09). */
    public static final String USER = "USER";
    /** Administrators. After login they land on /admin (02.03). */
    public static final String ADMIN = "ADMIN";
    /** The support team. */
    public static final String SUPPORT = "SUPPORT";

    /** The prefix Spring Security puts in front of a role name. */
    public static final String ROLE_PREFIX = "ROLE_";

    /** The authority stored for a new customer. */
    public static final String ROLE_USER = ROLE_PREFIX + USER;
}
