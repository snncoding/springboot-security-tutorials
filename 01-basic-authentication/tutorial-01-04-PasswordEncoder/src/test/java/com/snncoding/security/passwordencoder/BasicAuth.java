package com.snncoding.security.passwordencoder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Builds an HTTP Basic Authorization header by hand, so the tests show exactly what travels over the wire.
 * Tutorial 01.14 replaces this with the helpers of spring-security-test.
 */
public final class BasicAuth {

    private BasicAuth() {
    }

    public static String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    /** ROLE_USER */
    public static String alice() {
        return basic("alice", "alice-password");
    }

    /** ROLE_USER and ROLE_ADMIN */
    public static String bob() {
        return basic("bob", "bob-password");
    }

    /** ROLE_USER, legacy {noop} password that is upgraded to BCrypt on the first login */
    public static String dave() {
        return basic("dave", "dave-password");
    }

    /** ROLE_USER, but the account is disabled */
    public static String carol() {
        return basic("carol", "carol-password");
    }
}
