package com.snncoding.security.formlogin.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * The one {@link PasswordEncoder} of the application (since 01.04).
 * <p>
 * A {@code DelegatingPasswordEncoder}: it reads the prefix of a stored password ({@code {bcrypt}}, ...) and
 * hands the comparison to the matching encoder. New passwords (registration, reset, change) are encoded with
 * BCrypt and stored as {@code {bcrypt}$2a$10$...}.
 */
@Configuration
public class PasswordConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
