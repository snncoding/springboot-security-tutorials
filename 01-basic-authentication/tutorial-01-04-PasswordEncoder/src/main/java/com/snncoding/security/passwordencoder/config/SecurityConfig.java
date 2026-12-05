package com.snncoding.security.passwordencoder.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * AUTHORIZATION rules: which caller may reach which URL. Unchanged since tutorial 01.02.
 * Hashing passwords changes only how a login is checked, never which caller may reach which URL.
 * <p>
 * The users are NOT configured here: they come from the {@code UserDetailsService} bean in
 * {@link UserConfig}. HTTP Basic and form login find that bean on their own, through the
 * {@code AuthenticationManager} that Spring Security builds around it.
 * Tutorial 01.06 explains the {@link SecurityFilterChain} and the {@link HttpSecurity} DSL in depth.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Evaluated by the AuthorizationFilter, top to bottom; the first matching rule wins.
                .authorizeHttpRequests(auth -> auth
                        // Error pages must stay reachable, otherwise a 403 is hidden behind a 401.
                        .requestMatchers("/error").permitAll()
                        // Anyone, even an anonymous caller.
                        .requestMatchers("/api/public/**").permitAll()
                        // Only callers with the authority ROLE_ADMIN: bob.
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // Only callers with the authority ROLE_USER: alice and bob.
                        .requestMatchers("/api/user/**").hasRole("USER")
                        // Swagger UI and everything else: any authenticated caller.
                        .anyRequest().authenticated())
                // AUTHENTICATION mechanisms. Both ask our InMemoryUserDetailsManager for the user
                // and compare the password with the PasswordEncoder bean.
                .httpBasic(Customizer.withDefaults())
                .formLogin(Customizer.withDefaults());
        return http.build();
    }
}
