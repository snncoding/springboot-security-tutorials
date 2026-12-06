package com.snncoding.security.authenticationmanager.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The two security filter chains of tutorial 01.06, each with an AuthenticationManager we chose.
 * <p>
 * New in 01.07:
 * <ul>
 *   <li>The API chain uses the AuthenticationManager bean ({@code http.authenticationManager(...)}). Without
 *       that call a chain builds its own ProviderManager and ignores our bean
 *       (see GET /api/admin/authentication-manager).</li>
 *   <li>The web chain gets a manager of its own that only knows people: the partner's technical account
 *       cannot log in through the login page.</li>
 *   <li>{@code POST /api/auth/login} is open to everybody: the caller is not logged in yet, the endpoint
 *       itself asks the AuthenticationManager.</li>
 *   <li>That endpoint is excluded from CSRF protection. It reads the password from the body, sets no
 *       cookie and creates no session, so there is no logged-in browser state an attacker could abuse.
 *       Module 15 explains CSRF in full.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    /** The realm of the API chain: shown in the WWW-Authenticate challenge. */
    public static final String REALM = "Bookshop API";

    /** The JSON login endpoint of the API. */
    public static final String LOGIN_ENDPOINT = "/api/auth/login";

    /**
     * Chain 1, asked first: everything under /api/**. HTTP Basic, stateless, plus the JSON login endpoint.
     */
    @Bean
    @Order(1)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager)
            throws Exception {
        http
                .securityMatcher("/api/**")
                // New in 01.07: the BasicAuthenticationFilter of this chain uses our bean.
                .authenticationManager(authenticationManager)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/public/**").permitAll()
                        // New in 01.07: anybody may TRY to log in.
                        .requestMatchers(HttpMethod.POST, LOGIN_ENDPOINT).permitAll()
                        .requestMatchers("/api/partner/**").hasRole("PARTNER")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/user/**").hasRole("USER")
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.realmName(REALM))
                // New in 01.07: the first POST of the API. Only the login endpoint skips the CSRF check.
                .csrf(csrf -> csrf.ignoringRequestMatchers(LOGIN_ENDPOINT))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    /**
     * Chain 2, asked second: every other request. Web pages for people, form login and a session.
     */
    @Bean
    @Order(2)
    SecurityFilterChain webSecurityFilterChain(HttpSecurity http,
                                               UserDetailsService userDetailsService,
                                               UserDetailsPasswordService userDetailsPasswordService,
                                               PasswordEncoder passwordEncoder,
                                               AuthenticationEventPublisher authenticationEventPublisher)
            throws Exception {
        http
                // New in 01.07: the login form of this chain asks a manager that only knows people.
                .authenticationManager(AuthenticationConfig.webAuthenticationManager(
                        userDetailsService, userDetailsPasswordService, passwordEncoder, authenticationEventPublisher))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/").permitAll()
                        .anyRequest().authenticated())
                .formLogin(Customizer.withDefaults())
                .logout(Customizer.withDefaults());
        return http.build();
    }
}
