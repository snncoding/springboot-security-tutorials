package com.snncoding.security.passwordencoder.passwords;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Plain unit tests, no Spring context: what the encoders do with a password.
 */
class PasswordEncoderTests {

    private final PasswordEncoder bcrypt = new BCryptPasswordEncoder();
    private final PasswordEncoder delegating = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Test
    void bcryptProducesADifferentHashEveryTime() {
        String first = bcrypt.encode("bob-password");
        String second = bcrypt.encode("bob-password");

        // A new random salt per call: equal passwords never produce equal hashes.
        assertThat(first).isNotEqualTo(second);
        assertThat(bcrypt.matches("bob-password", first)).isTrue();
        assertThat(bcrypt.matches("bob-password", second)).isTrue();
    }

    @Test
    void aBcryptHashHasVersionCostSaltAndHash() {
        String hash = bcrypt.encode("bob-password");

        // $2a$ = version, 10 = cost factor (2^10 rounds), then 22 characters salt + 31 characters hash
        assertThat(hash).matches("\\$2a\\$10\\$[./A-Za-z0-9]{53}");
    }

    @Test
    void theCostFactorIsPartOfTheHash() {
        String hash = new BCryptPasswordEncoder(12).encode("bob-password");

        assertThat(hash).startsWith("$2a$12$");
        // The default encoder (cost 10) can still check it: the cost is read from the hash.
        assertThat(bcrypt.matches("bob-password", hash)).isTrue();
    }

    @Test
    void theDelegatingEncoderPrefixesNewHashesWithBcrypt() {
        String stored = delegating.encode("bob-password");

        assertThat(stored).startsWith("{bcrypt}$2a$10$");
        assertThat(delegating.matches("bob-password", stored)).isTrue();
    }

    @Test
    void theDelegatingEncoderStillUnderstandsOldFormats() {
        assertThat(delegating.matches("dave-password", "{noop}dave-password")).isTrue();
        assertThat(delegating.matches("wrong", "{noop}dave-password")).isFalse();
    }

    @Test
    void onlyHashesInAnOldFormatNeedAnUpgrade() {
        assertThat(delegating.upgradeEncoding("{noop}dave-password")).isTrue();
        assertThat(delegating.upgradeEncoding(delegating.encode("bob-password"))).isFalse();
    }

    @Test
    void aStoredPasswordWithoutPrefixIsRejected() {
        assertThatThrownBy(() -> delegating.matches("bob-password", "bob-password"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("each password must have a password encoding prefix");
    }

    @Test
    void anUnknownPrefixIsRejected() {
        assertThatThrownBy(() -> delegating.matches("bob-password", "{rot13}obo-cnffjbeq"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rot13");
    }
}
