package com.snncoding.security.authenticationprovider.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A plain unit test: no Spring context, just the view the web chain's manager reads.
 */
class PeopleOnlyUserDetailsServiceTests {

    private final UserDetailsService users = new InMemoryUserDetailsManager(
            User.withUsername("alice").password("{noop}x").roles("USER").build(),
            User.withUsername("partner").password("{noop}x").roles("PARTNER").build());

    private final UserDetailsService peopleOnly = new PeopleOnlyUserDetailsService(users);

    @Test
    void peopleAreReturnedUnchanged() {
        assertThat(peopleOnly.loadUserByUsername("alice").getUsername()).isEqualTo("alice");
    }

    @Test
    void technicalAccountsLookLikeUnknownUsers() {
        assertThatThrownBy(() -> peopleOnly.loadUserByUsername("partner"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void unknownUsersStayUnknown() {
        assertThatThrownBy(() -> peopleOnly.loadUserByUsername("mallory"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
