package com.snncoding.security.refresh.security;

/**
 * Every role of the application, in one place (since 01.09).
 * <p>
 * In the database and in Spring Security a role is an authority with the prefix ({@code ROLE_ADMIN}).
 * In the token it is written without the prefix ({@code "roles": ["ADMIN"]}): the token is read by other
 * programs too, and they should not have to know Spring's prefix (03.02).
 */
public final class Roles {

    private Roles() {
    }

    /** Customers. */
    public static final String USER = "USER";
    /** Administrators. */
    public static final String ADMIN = "ADMIN";
    /** The support team. */
    public static final String SUPPORT = "SUPPORT";

    /** The prefix Spring Security puts in front of a role name. */
    public static final String ROLE_PREFIX = "ROLE_";
}
