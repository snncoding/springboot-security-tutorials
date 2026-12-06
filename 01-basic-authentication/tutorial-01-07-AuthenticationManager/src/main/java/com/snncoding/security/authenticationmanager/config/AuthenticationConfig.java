package com.snncoding.security.authenticationmanager.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * New in 01.07: the AuthenticationManagers of the application, built by hand.
 * <p>
 * Until 01.06 Spring Security built them by itself: a global {@link ProviderManager} with a
 * {@link DaoAuthenticationProvider}, and one small ProviderManager per filter chain whose parent is the
 * global one. None of them was a bean, so our own code could not use them.
 * <p>
 * Now there are two managers:
 * <ul>
 *   <li>the {@link AuthenticationManager} bean: all users. The API chain and the JSON login endpoint use it.</li>
 *   <li>the web chain's own manager ({@link #webAuthenticationManager}): people only, no technical accounts.
 *       It is not a bean, so injecting {@code AuthenticationManager} stays unambiguous.</li>
 * </ul>
 */
@Configuration
public class AuthenticationConfig {

    /** The shared manager: every user of the user store. */
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                UserDetailsPasswordService userDetailsPasswordService,
                                                PasswordEncoder passwordEncoder,
                                                AuthenticationEventPublisher authenticationEventPublisher) {
        return providerManager(userDetailsService, userDetailsPasswordService, passwordEncoder,
                authenticationEventPublisher);
    }

    /** The web chain's manager: the same users, seen through {@link PeopleOnlyUserDetailsService}. */
    static AuthenticationManager webAuthenticationManager(UserDetailsService userDetailsService,
                                                          UserDetailsPasswordService userDetailsPasswordService,
                                                          PasswordEncoder passwordEncoder,
                                                          AuthenticationEventPublisher authenticationEventPublisher) {
        return providerManager(new PeopleOnlyUserDetailsService(userDetailsService), userDetailsPasswordService,
                passwordEncoder, authenticationEventPublisher);
    }

    /**
     * One ProviderManager with one DaoAuthenticationProvider. When you build a manager by hand,
     * Spring Boot no longer wires it for you: every line below replaces something Spring Security used to
     * do automatically, and leaving one out silently switches a feature off.
     */
    private static ProviderManager providerManager(UserDetailsService userDetailsService,
                                                   UserDetailsPasswordService userDetailsPasswordService,
                                                   PasswordEncoder passwordEncoder,
                                                   AuthenticationEventPublisher authenticationEventPublisher) {
        // The provider that checks a user name and a password: it loads the user from the
        // UserDetailsService, checks the account flags, then compares the password.
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        // Without this line the provider would create its own DelegatingPasswordEncoder.
        provider.setPasswordEncoder(passwordEncoder);
        // Without this line old hashes are no longer upgraded at login (tutorial 01.04).
        provider.setUserDetailsPasswordService(userDetailsPasswordService);

        // The manager: asks its providers in order until one of them can decide.
        ProviderManager manager = new ProviderManager(provider);
        // Without this line there are no success or failure events and the SecurityEventLogger stays silent.
        manager.setAuthenticationEventPublisher(authenticationEventPublisher);
        // The default, written out: after a successful login the password is removed from the result.
        manager.setEraseCredentialsAfterAuthentication(true);
        return manager;
    }
}
