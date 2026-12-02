package com.snncoding.security.defaultsecurity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.SecurityProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Checks the beans that Spring Boot creates for us when spring-boot-starter-security is present.
 */
@SpringBootTest
class DefaultSecurityApplicationTests {

    @Autowired
    private SecurityProperties securityProperties;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private SecurityFilterChain securityFilterChain;

    @Test
    void defaultUserIsNamedUser() {
        assertThat(securityProperties.getUser().getName()).isEqualTo("user");
    }

    @Test
    void defaultPasswordIsARandomUuid() {
        String password = securityProperties.getUser().getPassword();

        assertThat(securityProperties.getUser().isPasswordGenerated()).isTrue();
        assertThatCode(() -> UUID.fromString(password)).doesNotThrowAnyException();
    }

    @Test
    void defaultUserIsStoredInTheUserDetailsService() {
        UserDetails user = userDetailsService.loadUserByUsername("user");

        // {noop} means "plain text, no encoding". Tutorial 01.04 replaces it with a real PasswordEncoder.
        assertThat(user.getPassword()).isEqualTo("{noop}" + securityProperties.getUser().getPassword());
        assertThat(user.getAuthorities()).isEmpty();
    }

    @Test
    void defaultSecurityFilterChainIsCreated() {
        assertThat(securityFilterChain.getFilters()).isNotEmpty();
    }
}
