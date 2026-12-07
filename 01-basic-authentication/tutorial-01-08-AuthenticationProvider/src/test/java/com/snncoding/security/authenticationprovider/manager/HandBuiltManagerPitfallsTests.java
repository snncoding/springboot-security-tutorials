package com.snncoding.security.authenticationprovider.manager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What goes wrong when a ProviderManager is built by hand and a line is left out.
 * These managers are created inside the tests only; the application keeps its correct bean.
 */
@SpringBootTest
@RecordApplicationEvents
class HandBuiltManagerPitfallsTests {

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ApplicationEvents events;

    @Test
    void withoutAnEventPublisherNoEventIsPublished() {
        ProviderManager manager = new ProviderManager(provider());

        Authentication result = manager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("alice", "alice-password"));

        // The login worked, but nobody heard about it: no success event, no audit line.
        assertThat(result.isAuthenticated()).isTrue();
        assertThat(events.stream(AuthenticationSuccessEvent.class)).isEmpty();
    }

    @Test
    void withoutErasingThePasswordStaysInTheResult() {
        ProviderManager manager = new ProviderManager(provider());
        manager.setEraseCredentialsAfterAuthentication(false);

        Authentication result = manager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("alice", "alice-password"));

        // Anything that later logs or serializes this object can leak the password.
        assertThat(result.getCredentials()).isEqualTo("alice-password");
    }

    private DaoAuthenticationProvider provider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }
}
