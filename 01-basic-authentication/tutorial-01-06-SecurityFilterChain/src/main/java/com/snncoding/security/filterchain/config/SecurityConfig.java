package com.snncoding.security.filterchain.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Two security filter chains in one application.
 * <p>
 * New in 01.06: the application serves two kinds of clients. Programs call the REST API under
 * {@code /api/**} with HTTP Basic and keep no session (tutorial 01.05). People use the web pages with
 * a login form and a session. One {@link SecurityFilterChain} cannot be both, so there are two.
 * <p>
 * {@code FilterChainProxy} asks the chains in {@link Order} and uses the FIRST chain whose
 * {@code securityMatcher} matches the request. Only that chain's filters run; the other chain is
 * never consulted for that request.
 */
@Configuration
public class SecurityConfig {

    /** The realm of the API chain: shown in the WWW-Authenticate challenge. */
    public static final String REALM = "Bookshop API";

    /**
     * Chain 1, asked first: everything under /api/**. HTTP Basic only, stateless.
     */
    @Bean
    @Order(1)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                // This chain is responsible for /api/** and for nothing else.
                .securityMatcher("/api/**")
                // The rules of 01.05, plus the partner's own area.
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers("/api/partner/**").hasRole("PARTNER")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/user/**").hasRole("USER")
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.realmName(REALM))
                // No session for the API: a session cookie from the web chain is ignored here.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    /**
     * Chain 2, asked second: every other request. Web pages for people, form login and a session.
     * It has no securityMatcher, so it matches any request and must be the last chain.
     */
    @Bean
    @Order(2)
    SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // Error pages must stay reachable, otherwise a 403 is hidden behind a login redirect.
                        .requestMatchers("/error").permitAll()
                        // The shop's home page is public.
                        .requestMatchers("/").permitAll()
                        // Swagger UI, the account page and everything else: logged-in people.
                        .anyRequest().authenticated())
                // The generated login page at /login and the logout page at /logout (tutorial 01.01).
                .formLogin(Customizer.withDefaults())
                // Session creation stays at the default, IF_REQUIRED: the login is kept in the session.
                .logout(Customizer.withDefaults());
        return http.build();
    }
}
