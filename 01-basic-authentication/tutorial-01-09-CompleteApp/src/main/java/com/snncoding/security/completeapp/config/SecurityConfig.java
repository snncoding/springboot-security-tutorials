package com.snncoding.security.completeapp.config;

import com.snncoding.security.completeapp.apikey.ApiKeyAuthenticationConverter;
import com.snncoding.security.completeapp.errors.ProblemDetailsAccessDeniedHandler;
import com.snncoding.security.completeapp.errors.ProblemDetailsAuthenticationEntryPoint;
import com.snncoding.security.completeapp.errors.ProblemResponses;
import com.snncoding.security.completeapp.security.Roles;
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
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import org.springframework.security.web.authentication.AuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

/**
 * The two security filter chains of the complete application.
 * <p>
 * Since 01.06 to 01.08: an API chain (API key or HTTP Basic, stateless, JSON login endpoint) and a web chain
 * (form login, session), each with an AuthenticationManager we chose.
 * <p>
 * New in 01.09:
 * <ul>
 *   <li>Roles: a support area ({@code hasAnyRole}) and an export that needs an authority which is not a role
 *       ({@code hasAuthority}). {@code /api/me/**} is open to every logged-in caller.</li>
 *   <li>AuthenticationEntryPoint: every 401 of the API chain, whoever detects it, is written by
 *       {@link ProblemDetailsAuthenticationEntryPoint}.</li>
 *   <li>AccessDeniedHandler: every 403 of the API chain is written by {@link ProblemDetailsAccessDeniedHandler}.
 *   </li>
 *   <li>The web chain keeps its HTML-style answers: a redirect to /login, and an access-denied page.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    /** The realm of the API chain: shown in the WWW-Authenticate challenge. */
    public static final String REALM = "Bookshop API";

    /** The JSON login endpoint of the API. */
    public static final String LOGIN_ENDPOINT = "/api/auth/login";

    /** New in 01.09: the page the web chain shows for a 403. */
    public static final String ACCESS_DENIED_PAGE = "/access-denied";

    /**
     * Chain 1, asked first: everything under /api/**. API key or HTTP Basic, stateless, plus the JSON login
     * endpoint.
     */
    @Bean
    @Order(1)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager,
                                               ProblemResponses problems) throws Exception {
        // New in 01.09: one entry point and one access denied handler for the whole API chain.
        AuthenticationEntryPoint entryPoint = new ProblemDetailsAuthenticationEntryPoint(problems, REALM);
        AccessDeniedHandler accessDeniedHandler = new ProblemDetailsAccessDeniedHandler(problems);

        http
                .securityMatcher("/api/**")
                .authenticationManager(authenticationManager)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers(HttpMethod.POST, LOGIN_ENDPOINT).permitAll()
                        // New in 01.09: "who am I?" for every logged-in caller, whatever its roles.
                        .requestMatchers("/api/me/**").authenticated()
                        .requestMatchers("/api/partner/**").hasRole(Roles.PARTNER)
                        // New in 01.09: one of two roles is enough.
                        .requestMatchers("/api/support/**").hasAnyRole(Roles.SUPPORT, Roles.ADMIN)
                        // New in 01.09: an authority that is not a role. The name is written in full.
                        .requestMatchers("/api/reports/export").hasAuthority(Roles.REPORT_EXPORT)
                        .requestMatchers("/api/admin/**").hasRole(Roles.ADMIN)
                        .requestMatchers("/api/user/**").hasRole(Roles.USER)
                        .anyRequest().authenticated())
                // The Basic filter calls this entry point when a Basic header is wrong.
                .httpBasic(basic -> basic
                        .realmName(REALM)
                        .authenticationEntryPoint(entryPoint))
                // Since 01.08: API keys are read before the Basic header.
                .addFilterBefore(apiKeyFilter(authenticationManager, entryPoint), BasicAuthenticationFilter.class)
                // The ExceptionTranslationFilter calls these two when the AuthorizationFilter says no.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .csrf(csrf -> csrf.ignoringRequestMatchers(LOGIN_ENDPOINT))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    /**
     * Since 01.08: the filter that turns an {@code X-API-Key} header into a login attempt.
     * <p>
     * New in 01.09: a refused key no longer gets an empty 401. The failure handler hands the exception to the
     * same entry point as a wrong Basic header, so every 401 of the API looks the same.
     * <p>
     * Not a bean: a Filter bean would ALSO be registered by Spring Boot as a servlet filter for every request.
     */
    static AuthenticationFilter apiKeyFilter(AuthenticationManager authenticationManager,
                                             AuthenticationEntryPoint entryPoint) {
        AuthenticationFilter filter = new AuthenticationFilter(authenticationManager,
                new ApiKeyAuthenticationConverter());
        // On success the request simply continues to the controller (01.08).
        filter.setSuccessHandler((request, response, authentication) -> {
        });
        // New in 01.09: on failure, the entry point writes the 401.
        filter.setFailureHandler(new AuthenticationEntryPointFailureHandler(entryPoint));
        return filter;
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
                .authenticationManager(AuthenticationConfig.webAuthenticationManager(
                        userDetailsService, userDetailsPasswordService, passwordEncoder, authenticationEventPublisher))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error", "/", ACCESS_DENIED_PAGE).permitAll()
                        // New in 01.09: a page for administrators, to see the web chain's 403.
                        .requestMatchers("/admin").hasRole(Roles.ADMIN)
                        .anyRequest().authenticated())
                .formLogin(Customizer.withDefaults())
                .logout(Customizer.withDefaults())
                // New in 01.09: a 403 shows a page for people instead of an error. The entry point stays the
                // default of form login: a redirect to /login.
                .exceptionHandling(exceptions -> exceptions.accessDeniedPage(ACCESS_DENIED_PAGE));
        return http.build();
    }
}
