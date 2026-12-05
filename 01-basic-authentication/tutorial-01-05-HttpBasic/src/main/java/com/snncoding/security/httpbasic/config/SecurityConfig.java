package com.snncoding.security.httpbasic.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * An API secured with HTTP Basic only.
 * <p>
 * New in 01.05: form login is gone, so every unauthenticated request is answered by HTTP Basic's
 * challenge: {@code 401} with {@code WWW-Authenticate: Basic realm="Bookshop API", charset="UTF-8"}.
 * The API is stateless: HTTP Basic sends the credentials with every request, so the server keeps no
 * session and sets no cookie. The authorization rules are those of tutorial 01.02.
 * Tutorial 01.06 explains the {@link SecurityFilterChain} and the {@link HttpSecurity} DSL in depth.
 */
@Configuration
public class SecurityConfig {

    /** The realm: the name of the protected area, shown by browsers in their login dialog. */
    public static final String REALM = "Bookshop API";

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
                        // Only callers with the authority ROLE_USER: alice, bob and erin.
                        .requestMatchers("/api/user/**").hasRole("USER")
                        // Swagger UI and everything else: any authenticated caller.
                        .anyRequest().authenticated())
                // The only authentication mechanism. realmName(...) replaces the default realm "Realm"
                // in the WWW-Authenticate header of every 401.
                .httpBasic(basic -> basic.realmName(REALM))
                // No HTTP session: every request carries its own credentials. Without this line a
                // rejected anonymous request still creates a session, because Spring Security saves
                // the request in it for a later redirect (the request cache). Module 11 covers sessions.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }
}
