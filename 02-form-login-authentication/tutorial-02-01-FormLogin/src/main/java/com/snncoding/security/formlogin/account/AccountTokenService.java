package com.snncoding.security.formlogin.account;

import com.snncoding.security.formlogin.user.UserAccount;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and checks the one-time tokens of the verification and password reset mails.
 * <p>
 * The rules, all of them OWASP advice:
 * <ul>
 *   <li>Random: 32 bytes from {@link SecureRandom}, sent as 43 URL-safe characters. Not a UUID, not a user id,
 *       not a timestamp: nothing an attacker can guess.</li>
 *   <li>Stored as a hash: the database holds SHA-256(token). A leaked backup does not leak working links.
 *       A fast hash is enough here, unlike passwords, because the token has 256 random bits.</li>
 *   <li>One purpose: a VERIFY_EMAIL token cannot be used on the reset page.</li>
 *   <li>Short-lived and single-use: an expiry time, and {@code used_at} once it worked.</li>
 *   <li>Only the newest counts: issuing a token cancels the user's older unused tokens of the same purpose.</li>
 * </ul>
 */
@Service
public class AccountTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountTokenRepository tokens;
    private final Clock clock;

    public AccountTokenService(AccountTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    /** Creates a token for the user and returns it in clear text, to be put into a link. */
    @Transactional
    public String issue(UserAccount user, TokenPurpose purpose, Duration validity) {
        Instant now = clock.instant();
        // Only the newest link works: older unused tokens of the same purpose are cancelled.
        tokens.findByUserAndPurposeAndUsedAtIsNull(user, purpose).forEach(old -> old.markUsed(now));
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new AccountToken(hash(token), purpose, user, now.plus(validity)));
        return token;
    }

    /** Finds a usable token without using it: the reset page shows its form only for a valid link. */
    @Transactional(readOnly = true)
    public Optional<UserAccount> peek(String token, TokenPurpose purpose) {
        return find(token, purpose).map(AccountToken::getUser);
    }

    /** Uses a token: returns its user once; afterwards the token is spent. */
    @Transactional
    public Optional<UserAccount> consume(String token, TokenPurpose purpose) {
        Optional<AccountToken> found = find(token, purpose);
        found.ifPresent(t -> t.markUsed(clock.instant()));
        return found.map(AccountToken::getUser);
    }

    private Optional<AccountToken> find(String token, TokenPurpose purpose) {
        if (token == null || token.isBlank() || token.length() > 100) {
            return Optional.empty();
        }
        return tokens.findByTokenHashAndPurpose(hash(token), purpose)
                .filter(t -> t.isUsable(clock.instant()));
    }

    static String hash(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is part of every Java runtime", e);
        }
    }
}
