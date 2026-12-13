package com.snncoding.security.completeapp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks what the user store holds: hashes, not passwords.
 */
@SpringBootTest
class StoredUsersTests {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void theApplicationHasExactlyOnePasswordEncoderAndItDelegates() {
        assertThat(context.getBeansOfType(PasswordEncoder.class)).hasSize(1);
        assertThat(passwordEncoder).isInstanceOf(DelegatingPasswordEncoder.class);
    }

    @Test
    void everyUserIsStoredAsABcryptHash() {
        for (String name : new String[] {"alice", "bob", "carol", "erin", "partner", "frank"}) {
            String stored = userDetailsService.loadUserByUsername(name).getPassword();

            assertThat(stored).startsWith("{bcrypt}$2a$10$");
            // {bcrypt} + 60 characters of BCrypt output
            assertThat(stored).hasSize("{bcrypt}".length() + 60);
            assertThat(stored).doesNotContain(name + "-password");
        }
    }

    @Test
    void theStoredHashMatchesTheRawPasswordOnlyThroughTheEncoder() {
        UserDetails bob = userDetailsService.loadUserByUsername("bob");

        assertThat(bob.getPassword()).isNotEqualTo("{noop}bob-password");
        assertThat(passwordEncoder.matches("bob-password", bob.getPassword())).isTrue();
        assertThat(passwordEncoder.matches("BOB-PASSWORD", bob.getPassword())).isFalse();
    }

    @Test
    void theRolesAndFlagsAreTheSameAsIn0103ExceptBobsNewAuthority() {
        // New in 01.09: bob has two roles and one authority that is not a role.
        assertThat(userDetailsService.loadUserByUsername("bob").getAuthorities()).hasSize(3);
        assertThat(userDetailsService.loadUserByUsername("carol").isEnabled()).isFalse();
    }

    @Test
    void frankIsEnabledButLocked() {
        UserDetails frank = userDetailsService.loadUserByUsername("frank");

        assertThat(frank.isEnabled()).isTrue();
        assertThat(frank.isAccountNonLocked()).isFalse();
    }

    @Test
    void thePartnerHasOnlyThePartnerRole() {
        assertThat(userDetailsService.loadUserByUsername("partner").getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_PARTNER");
    }
}
