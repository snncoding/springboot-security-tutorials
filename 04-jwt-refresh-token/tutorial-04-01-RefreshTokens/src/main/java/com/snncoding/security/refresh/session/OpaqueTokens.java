package com.snncoding.security.refresh.session;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 04.01 Refresh Fundamentals: a refresh token is NOT a JWT. It is 32 random bytes, Base64URL: 43 characters
 * that mean nothing and contain nothing. Only the server's table gives them a meaning.
 * <p>
 * 04.02 Persistence: the table stores the SHA-256 hash of the token. A fast hash is right here, unlike for
 * passwords (01.04): the token has 256 bits of randomness, nobody can guess it, so there is nothing to slow
 * down. And a fast, unsalted hash can be looked up: hash what the client sends, find the row.
 */
public final class OpaqueTokens {

    /** 256 bits, as many as the HS256 key of the access tokens. */
    static final int TOKEN_BYTES = 32;

    private static final SecureRandom RANDOM = new SecureRandom();

    private OpaqueTokens() {
    }

    /** A new random token, for example {@code Xq3v...} (43 characters, URL-safe, no padding). */
    public static String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256, as 64 hex characters: what the database stores and searches for. */
    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        }
        catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Every Java runtime has SHA-256", ex);
        }
    }
}
