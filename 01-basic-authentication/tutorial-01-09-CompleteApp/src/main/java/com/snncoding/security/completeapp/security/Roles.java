package com.snncoding.security.completeapp.security;

/**
 * New in 01.09: every role and authority of the application, in one place.
 * <p>
 * A <b>role</b> is an authority whose name starts with {@code ROLE_}. In code we write the role without the
 * prefix ({@code roles("ADMIN")}, {@code hasRole("ADMIN")}); Spring adds it. An <b>authority</b> that is not a
 * role is written in full ({@code authorities("REPORT_EXPORT")}, {@code hasAuthority("REPORT_EXPORT")}).
 * <p>
 * Constants instead of string literals: a typo in a role name gives a 403 at runtime and no compiler error.
 */
public final class Roles {

    private Roles() {
    }

    /** Customers. */
    public static final String USER = "USER";
    /** Administrators. */
    public static final String ADMIN = "ADMIN";
    /** New in 01.09: the support team. Reads tickets, not the admin area. */
    public static final String SUPPORT = "SUPPORT";
    /** The partner company's script (01.06). */
    public static final String PARTNER = "PARTNER";

    /** The prefix Spring Security puts in front of a role name. */
    public static final String ROLE_PREFIX = "ROLE_";

    /** New in 01.09: a single permission, not a role. Who holds it may download the order export. */
    public static final String REPORT_EXPORT = "REPORT_EXPORT";
}
