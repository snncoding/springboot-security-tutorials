package com.snncoding.security.authnvsauthz;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Builds an HTTP Basic Authorization header by hand, so the tests show exactly what travels over the wire.
 * Tutorial 01.14 replaces this with the helpers of spring-security-test.
 */
public final class BasicAuth {

    public static final String ALICE = "alice";
    public static final String ALICE_PASSWORD = "alice-password";

    private BasicAuth() {
    }

    public static String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    public static String alice() {
        return basic(ALICE, ALICE_PASSWORD);
    }
}
