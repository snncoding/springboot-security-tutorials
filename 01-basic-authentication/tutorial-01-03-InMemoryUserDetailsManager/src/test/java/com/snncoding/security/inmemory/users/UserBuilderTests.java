package com.snncoding.security.inmemory.users;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Plain unit tests, no Spring context: what the User builder produces.
 */
class UserBuilderTests {

    @Test
    void rolesAddTheRolePrefix() {
        UserDetails user = User.withUsername("bob").password("{noop}x").roles("USER", "ADMIN").build();

        assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void aRoleThatAlreadyStartsWithThePrefixIsRejected() {
        assertThatThrownBy(() -> User.withUsername("bob").password("{noop}x").roles("ROLE_ADMIN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ROLE_ADMIN");
    }

    @Test
    void authoritiesAreStoredExactlyAsWritten() {
        UserDetails user = User.withUsername("bob").password("{noop}x")
                .authorities("ROLE_ADMIN", "report:read").build();

        assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "report:read");
    }

    @Test
    void theLastCallOfRolesOrAuthoritiesWins() {
        UserDetails user = User.withUsername("bob").password("{noop}x")
                .roles("ADMIN")
                .authorities("report:read")
                .build();

        // authorities(...) replaced the roles: ROLE_ADMIN is gone
        assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("report:read");
    }

    @Test
    void allFourAccountFlagsAreTrueByDefault() {
        UserDetails user = User.withUsername("alice").password("{noop}x").roles("USER").build();

        assertThat(user.isEnabled()).isTrue();
        assertThat(user.isAccountNonLocked()).isTrue();
        assertThat(user.isAccountNonExpired()).isTrue();
        assertThat(user.isCredentialsNonExpired()).isTrue();
    }

    @Test
    void theBuilderFlagsAreWrittenNegatively() {
        UserDetails user = User.withUsername("dave").password("{noop}x").roles("USER")
                .disabled(true)
                .accountLocked(true)
                .build();

        assertThat(user.isEnabled()).isFalse();
        assertThat(user.isAccountNonLocked()).isFalse();
    }

    @Test
    void aUserWithoutPasswordCanBeBuilt() {
        // Allowed, because some logins need no password at all (passwordless login, module 24).
        UserDetails user = User.withUsername("erin").roles("USER").build();

        assertThat(user.getPassword()).isNull();
    }
}
