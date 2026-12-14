package com.snncoding.security.refresh.config;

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
 * 03.05 Authentication API: the {@link AuthenticationManager} behind {@code POST /api/auth/login}.
 * <p>
 * The same manager as in 01.07: a {@code ProviderManager} with one {@code DaoAuthenticationProvider} that loads
 * the user from the database and compares the password. It is a bean because the login controller calls it
 * directly. The filter chain does not use it: requests with a token never compare a password.
 */
@Configuration
public class AuthenticationConfig {

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                UserDetailsPasswordService userDetailsPasswordService,
                                                PasswordEncoder passwordEncoder,
                                                AuthenticationEventPublisher authenticationEventPublisher) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setUserDetailsPasswordService(userDetailsPasswordService);

        ProviderManager manager = new ProviderManager(provider);
        // Login successes and failures become events, and the SecurityEventLogger writes them to the log.
        manager.setAuthenticationEventPublisher(authenticationEventPublisher);
        return manager;
    }
}
