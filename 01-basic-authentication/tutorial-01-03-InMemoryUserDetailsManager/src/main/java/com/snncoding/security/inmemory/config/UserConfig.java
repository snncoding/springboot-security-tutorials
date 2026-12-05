package com.snncoding.security.inmemory.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * AUTHENTICATION data: the users of the application, defined in code.
 * <p>
 * Declaring a {@code UserDetailsService} bean (an {@link InMemoryUserDetailsManager} is one) makes
 * Spring Boot back off: its own user from {@code spring.security.user.*} is no longer created.
 * <p>
 * The passwords are still plain text, marked with the {@code {noop}} prefix. That is fine for learning
 * only. Tutorial 01.04 replaces them with BCrypt hashes.
 */
@Configuration
public class UserConfig {

    @Bean
    InMemoryUserDetailsManager userDetailsService() {
        // A normal user: may call /api/user/**, gets 403 on /api/admin/**.
        UserDetails alice = User.withUsername("alice")
                .password("{noop}alice-password")
                .roles("USER")
                .build();

        // An administrator: the first user in this series who can reach /api/admin/**.
        UserDetails bob = User.withUsername("bob")
                .password("{noop}bob-password")
                .roles("USER", "ADMIN")
                .build();

        // A disabled account: the password is correct, but the login is refused (401).
        UserDetails carol = User.withUsername("carol")
                .password("{noop}carol-password")
                .roles("USER")
                .disabled(true)
                .build();

        return new InMemoryUserDetailsManager(alice, bob, carol);
    }
}
