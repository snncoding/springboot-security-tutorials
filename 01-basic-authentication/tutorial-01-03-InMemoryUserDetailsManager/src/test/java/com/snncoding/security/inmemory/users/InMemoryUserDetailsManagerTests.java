package com.snncoding.security.inmemory.users;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Plain unit tests, no Spring context: the UserDetailsManager operations of InMemoryUserDetailsManager.
 * Every test gets a fresh manager, so the application's users are never touched.
 */
class InMemoryUserDetailsManagerTests {

    private InMemoryUserDetailsManager manager;

    @BeforeEach
    void setUp() {
        manager = new InMemoryUserDetailsManager(
                User.withUsername("alice").password("{noop}alice-password").roles("USER").build());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void loadUserByUsernameFindsAStoredUser() {
        assertThat(manager.loadUserByUsername("alice").getPassword()).isEqualTo("{noop}alice-password");
    }

    @Test
    void anUnknownUserThrowsUsernameNotFoundException() {
        assertThatThrownBy(() -> manager.loadUserByUsername("mallory"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void lookupIgnoresTheCaseOfTheUserName() {
        assertThat(manager.userExists("Alice")).isTrue();
        assertThat(manager.loadUserByUsername("ALICE").getUsername()).isEqualTo("alice");
    }

    @Test
    void everyLookupReturnsANewCopy() {
        UserDetails first = manager.loadUserByUsername("alice");
        UserDetails second = manager.loadUserByUsername("alice");

        // Callers can never change the stored user through the returned object
        assertThat(first).isNotSameAs(second).isEqualTo(second);
    }

    @Test
    void createUserAddsAUserAtRuntime() {
        manager.createUser(User.withUsername("dave").password("{noop}dave-password").roles("USER").build());

        assertThat(manager.userExists("dave")).isTrue();
    }

    @Test
    void createUserRefusesAnExistingName() {
        assertThatThrownBy(() -> manager.createUser(
                User.withUsername("alice").password("{noop}other").roles("ADMIN").build()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updateUserReplacesTheStoredUser() {
        manager.updateUser(
                User.withUsername("alice").password("{noop}alice-password").roles("USER", "ADMIN").build());

        assertThat(manager.loadUserByUsername("alice").getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void deleteUserRemovesTheUser() {
        manager.deleteUser("alice");

        assertThat(manager.userExists("alice")).isFalse();
    }

    @Test
    void changePasswordNeedsAnAuthenticatedUser() {
        // changePassword changes the password of the CURRENT user, taken from the SecurityContext
        assertThatThrownBy(() -> manager.changePassword("alice-password", "new-password"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void changePasswordChangesThePasswordOfTheCurrentUser() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of()));

        manager.changePassword("alice-password", "{noop}new-password");

        assertThat(manager.loadUserByUsername("alice").getPassword()).isEqualTo("{noop}new-password");
    }

    @Test
    void withoutAnAuthenticationManagerTheOldPasswordIsNotChecked() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("alice", null, List.of()));

        // A wrong old password is accepted! Call setAuthenticationManager(...) to re-check it.
        manager.changePassword("this-is-not-the-old-password", "{noop}new-password");

        assertThat(manager.loadUserByUsername("alice").getPassword()).isEqualTo("{noop}new-password");
    }
}
