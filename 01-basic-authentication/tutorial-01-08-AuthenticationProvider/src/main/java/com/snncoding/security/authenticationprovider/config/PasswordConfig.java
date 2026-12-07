package com.snncoding.security.authenticationprovider.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * The one {@link PasswordEncoder} of the application.
 * <p>
 * {@link PasswordEncoderFactories#createDelegatingPasswordEncoder()} returns a
 * {@code DelegatingPasswordEncoder}. It reads the prefix of a stored password ({@code {bcrypt}},
 * {@code {noop}}, {@code {pbkdf2}}, ...) and hands the comparison to the matching encoder.
 * New passwords are always encoded with the default, BCrypt, and get the prefix {@code {bcrypt}}.
 * <p>
 * Spring Security would create the same encoder by itself if this bean were missing. Declaring it
 * makes the choice visible and lets other beans (the user store, tests) inject it.
 */
@Configuration
public class PasswordConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
