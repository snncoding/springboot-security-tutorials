package com.snncoding.security.formlogin.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.snncoding.security.formlogin.WebTestSupport;
import com.snncoding.security.formlogin.user.UserAccount;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * 02.07 JPA Users: the seed users, as Flyway created them, read through Spring Data JPA.
 */
class UserAccountRepositoryTests extends WebTestSupport {

    @Autowired
    private UserAccountRepository users;

    @Test
    void flywaySeededTheUsersOfModule01() {
        assertThat(users.findAllByOrderByUsernameAsc()).extracting(UserAccount::getUsername)
                .containsExactly("alice", "bob", "carol", "dave", "erin", "frank", "gina");
    }

    @Test
    void authoritiesAreLoadedWithTheUser() {
        assertThat(users.findByUsername("bob").orElseThrow().getAuthorities())
                .containsExactly("ROLE_ADMIN", "ROLE_USER");
    }

    @Test
    void onlyHashesAreStored() {
        assertThat(users.findAll()).allSatisfy(user ->
                assertThat(user.getPassword()).startsWith("{bcrypt}$2a$10$"));
    }

    @Test
    void theFlagsOfTheSpecialAccounts() {
        assertThat(users.findByUsername("carol").orElseThrow().isEnabled()).isFalse();
        assertThat(users.findByUsername("frank").orElseThrow().isAccountLocked()).isTrue();
        assertThat(users.findByUsername("gina").orElseThrow().isEmailVerified()).isFalse();
        assertThat(users.findByUsername("alice").orElseThrow().canLogIn()).isTrue();
    }

    @Test
    void emailLookupIgnoresCase() {
        assertThat(users.findByEmailIgnoreCase("ALICE@Bookshop.Example")).isPresent();
    }

    @Test
    void theDatabaseRefusesASecondAlice() {
        assertThatThrownBy(() -> users.saveAndFlush(
                new UserAccount("alice", "other@example.com", "{bcrypt}x", Set.of("ROLE_USER"), Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
