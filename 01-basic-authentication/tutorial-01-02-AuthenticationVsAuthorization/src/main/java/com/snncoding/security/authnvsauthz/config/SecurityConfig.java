package com.snncoding.security.authnvsauthz.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Authorization rules: which caller may reach which URL.
 * <p>
 * This is a first, small look at a custom {@link SecurityFilterChain}. Tutorial 01.06 explains the
 * class and the {@link HttpSecurity} DSL in depth. Here we only need it to write authorization rules
 * that are more interesting than "every authenticated user may do everything".
 * <p>
 * Authentication is NOT configured here: the user comes from {@code spring.security.user.*} in
 * application.properties, and HTTP Basic / form login read the credentials.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // AUTHORIZATION: evaluated by the AuthorizationFilter, the LAST filter of the chain,
                // after the authentication filters have decided who the caller is.
                // The rules are checked top to bottom; the first matching rule wins.
                .authorizeHttpRequests(auth -> auth
                        // Error pages must stay reachable, otherwise a 403 is hidden behind a 401
                        // (see tutorial 01.01, step 7).
                        .requestMatchers("/error").permitAll()
                        // Anyone, even an anonymous caller.
                        .requestMatchers("/api/public/**").permitAll()
                        // Only callers with the authority ROLE_ADMIN.
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // Only callers with the authority ROLE_USER.
                        .requestMatchers("/api/user/**").hasRole("USER")
                        // Swagger UI and everything else: any authenticated caller.
                        .anyRequest().authenticated())
                // AUTHENTICATION mechanisms, the same two that Spring Boot enabled in 01.01.
                .httpBasic(Customizer.withDefaults())
                .formLogin(Customizer.withDefaults());
        return http.build();
    }
}
