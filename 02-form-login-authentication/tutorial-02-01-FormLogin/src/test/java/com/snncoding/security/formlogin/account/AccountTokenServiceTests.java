package com.snncoding.security.formlogin.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.snncoding.security.formlogin.WebTestSupport;
import com.snncoding.security.formlogin.user.UserAccount;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The one-time tokens of 02.10 and 02.11: random, stored as a hash, one purpose, single use.
 */
class AccountTokenServiceTests extends WebTestSupport {

    @Autowired
    private AccountTokenService tokens;

    @Autowired
    private UserAccountRepository users;

    private UserAccount alice() {
        return users.findByUsername("alice").orElseThrow();
    }

    @Test
    void theDatabaseHoldsOnlyTheHash() {
        String token = tokens.issue(alice(), TokenPurpose.RESET_PASSWORD, Duration.ofMinutes(30));

        String stored = jdbc.queryForObject("select token_hash from account_token", String.class);
        assertThat(stored).isNotEqualTo(token).hasSize(64).isEqualTo(AccountTokenService.hash(token));
    }

    @Test
    void tokensAreRandomAndUrlSafe() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            String token = tokens.issue(alice(), TokenPurpose.RESET_PASSWORD, Duration.ofMinutes(30));
            assertThat(token).hasSize(43).matches("[A-Za-z0-9_-]+");
            seen.add(token);
        }
        assertThat(seen).hasSize(20);
    }

    @Test
    void peekDoesNotSpendConsumeDoes() {
        String token = tokens.issue(alice(), TokenPurpose.RESET_PASSWORD, Duration.ofMinutes(30));

        assertThat(tokens.peek(token, TokenPurpose.RESET_PASSWORD)).isPresent();
        assertThat(tokens.peek(token, TokenPurpose.RESET_PASSWORD)).isPresent();
        assertThat(tokens.consume(token, TokenPurpose.RESET_PASSWORD)).isPresent();
        assertThat(tokens.consume(token, TokenPurpose.RESET_PASSWORD)).isEmpty();
    }

    @Test
    void aTokenOnlyWorksForItsPurpose() {
        String token = tokens.issue(alice(), TokenPurpose.VERIFY_EMAIL, Duration.ofHours(24));

        assertThat(tokens.consume(token, TokenPurpose.RESET_PASSWORD)).isEmpty();
        assertThat(tokens.consume(token, TokenPurpose.VERIFY_EMAIL)).isPresent();
    }

    @Test
    void aTokenWithoutTimeLeftIsExpiredAtOnce() {
        String token = tokens.issue(alice(), TokenPurpose.RESET_PASSWORD, Duration.ZERO);

        assertThat(tokens.consume(token, TokenPurpose.RESET_PASSWORD)).isEmpty();
    }

    @Test
    void nonsenseIsRejectedWithoutADatabaseError() {
        assertThat(tokens.consume(null, TokenPurpose.RESET_PASSWORD)).isEmpty();
        assertThat(tokens.consume("", TokenPurpose.RESET_PASSWORD)).isEmpty();
        assertThat(tokens.consume("x".repeat(5000), TokenPurpose.RESET_PASSWORD)).isEmpty();
    }
}
