package com.snncoding.security.completeapp;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Builds an HTTP Basic Authorization header by hand, so the tests show exactly what travels over the wire.
 * Since 01.09 most tests use httpBasic() of spring-security-test instead. This helper stays for the tests
 * that are about the header itself (HttpBasicHeaderTests).
 */
public final class BasicAuth {

    private BasicAuth() {
    }

    /** "Basic " + Base64(username ":" password), with the bytes taken as UTF-8, as curl and browsers do. */
    public static String basic(String username, String password) {
        return basic(username, password, StandardCharsets.UTF_8);
    }

    /** The same header with another character set, to show what the server expects. */
    public static String basic(String username, String password, Charset charset) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(charset));
    }

    /** ROLE_USER */
    public static String alice() {
        return basic("alice", "alice-password");
    }

    /** ROLE_USER and ROLE_ADMIN */
    public static String bob() {
        return basic("bob", "bob-password");
    }

    /** ROLE_USER; the password contains a colon and a non-ASCII letter */
    public static String erin() {
        return basic("erin", "b\u00fccher:2026");
    }

    /** ROLE_PARTNER only: the partner's technical account */
    public static String partner() {
        return basic("partner", "partner-password");
    }

    /** ROLE_USER, but the account is disabled */
    public static String carol() {
        return basic("carol", "carol-password");
    }

    /** ROLE_USER, but the account is locked (new in 01.07) */
    public static String frank() {
        return basic("frank", "frank-password");
    }
}
