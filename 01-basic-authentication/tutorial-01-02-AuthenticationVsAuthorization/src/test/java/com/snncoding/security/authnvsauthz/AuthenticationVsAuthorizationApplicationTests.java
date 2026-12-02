package com.snncoding.security.authnvsauthz;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.SecurityProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Checks the AUTHENTICATION side: which user exists and which authorities it carries.
 */
@SpringBootTest
class AuthenticationVsAuthorizationApplicationTests {

    @Autowired
    private SecurityProperties securityProperties;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    void userComesFromApplicationProperties() {
        assertThat(securityProperties.getUser().getName()).isEqualTo("alice");
        assertThat(securityProperties.getUser().isPasswordGenerated()).isFalse();
    }

    @Test
    void aliceIsStoredWithRoleUserOnly() {
        UserDetails alice = userDetailsService.loadUserByUsername("alice");

        // spring.security.user.roles=USER becomes the authority ROLE_USER (prefix added by Spring)
        assertThat(alice.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_USER");
        assertThat(alice.getPassword()).isEqualTo("{noop}alice-password");
    }

    @Test
    void theGeneratedDefaultUserNoLongerExists() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("user"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
