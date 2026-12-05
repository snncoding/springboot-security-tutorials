package com.snncoding.security.inmemory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Checks the user store of the running application: which users exist and what is stored for each.
 */
@SpringBootTest
class InMemoryUsersTests {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    void ourInMemoryUserDetailsManagerIsTheOnlyUserDetailsService() {
        assertThat(context.getBeansOfType(UserDetailsService.class)).hasSize(1);
        assertThat(userDetailsService).isInstanceOf(InMemoryUserDetailsManager.class);
    }

    @Test
    void aliceHasRoleUserOnly() {
        UserDetails alice = userDetailsService.loadUserByUsername("alice");

        assertThat(authorities(alice)).containsExactly("ROLE_USER");
        assertThat(alice.getPassword()).isEqualTo("{noop}alice-password");
        assertThat(alice.isEnabled()).isTrue();
    }

    @Test
    void bobHasRoleUserAndRoleAdmin() {
        UserDetails bob = userDetailsService.loadUserByUsername("bob");

        assertThat(authorities(bob)).containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
        assertThat(bob.isEnabled()).isTrue();
    }

    @Test
    void carolExistsButIsDisabled() {
        UserDetails carol = userDetailsService.loadUserByUsername("carol");

        assertThat(carol.isEnabled()).isFalse();
        // The other three flags keep their default value: true
        assertThat(carol.isAccountNonLocked()).isTrue();
        assertThat(carol.isAccountNonExpired()).isTrue();
        assertThat(carol.isCredentialsNonExpired()).isTrue();
    }

    @Test
    void springBootsDefaultUserIsGone() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("user"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void userNamesAreCaseInsensitiveInMemory() {
        // InMemoryUserDetailsManager stores and looks up user names in lower case
        assertThat(userDetailsService.loadUserByUsername("ALICE").getUsername()).isEqualTo("alice");
    }

    private static Iterable<String> authorities(UserDetails user) {
        return user.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
    }
}
