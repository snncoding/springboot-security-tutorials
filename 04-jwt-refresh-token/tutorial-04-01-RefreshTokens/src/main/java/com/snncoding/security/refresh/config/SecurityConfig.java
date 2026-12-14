package com.snncoding.security.refresh.config;

import com.snncoding.security.refresh.errors.JwtAuthenticationEntryPoint;
import com.snncoding.security.refresh.errors.ProblemDetailsAccessDeniedHandler;
import com.snncoding.security.refresh.errors.ProblemResponses;
import com.snncoding.security.refresh.security.JwtAuthenticationFilter;
import com.snncoding.security.refresh.security.Roles;
import com.snncoding.security.refresh.token.AccessTokenVerifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * The security filter chain of the bookshop API.
 * <ul>
 *   <li>03.05: {@code POST /api/auth/login} is open; it checks the password and issues a token.</li>
 *   <li>03.06: the {@link JwtAuthenticationFilter} reads the token of every other request.</li>
 *   <li>03.07: no session. The SecurityContext lives for one request and is built from the token.</li>
 *   <li>03.09: every 401 and 403 is problem+json, with the RFC 6750 {@code WWW-Authenticate: Bearer} header.</li>
 *   <li>03.10: CSRF protection is off (no cookie authenticates a request), CORS is on for the SPA.</li>
 *   <li>04.01: {@code POST /api/auth/refresh} is open: the refresh token in the body is its credential.</li>
 *   <li>04.05: {@code POST /api/auth/logout} is open (the access token may already be expired);
 *       {@code POST /api/auth/logout-all} needs a valid access token.</li>
 *   <li>04.06: the JWT filter refuses access tokens on the denylist, via the {@link AccessTokenVerifier}.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    public static final String LOGIN_ENDPOINT = "/api/auth/login";
    public static final String REFRESH_ENDPOINT = "/api/auth/refresh";
    public static final String LOGOUT_ENDPOINT = "/api/auth/logout";
    public static final String LOGOUT_ALL_ENDPOINT = "/api/auth/logout-all";

    @Bean
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, AccessTokenVerifier verifier,
                                               ProblemResponses problems) throws Exception {
        AuthenticationEntryPoint entryPoint = new JwtAuthenticationEntryPoint(problems);

        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers(HttpMethod.POST, LOGIN_ENDPOINT, REFRESH_ENDPOINT, LOGOUT_ENDPOINT).permitAll()
                        .requestMatchers(HttpMethod.POST, LOGOUT_ALL_ENDPOINT).authenticated()
                        .requestMatchers("/api/me/**").authenticated()
                        .requestMatchers("/api/orders/**").hasRole(Roles.USER)
                        .requestMatchers("/api/support/**").hasAnyRole(Roles.SUPPORT, Roles.ADMIN)
                        .requestMatchers("/api/admin/**").hasRole(Roles.ADMIN)
                        .anyRequest().authenticated())
                // 03.06: our filter, where the other "read the credentials" filters would be.
                .addFilterBefore(new JwtAuthenticationFilter(verifier, entryPoint),
                        UsernamePasswordAuthenticationFilter.class)
                // 03.07: never create a session, never read the SecurityContext from one.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 03.10: CSRF attacks ride on cookies the browser adds by itself. This API has none.
                .csrf(AbstractHttpConfigurer::disable)
                // 03.10: the CorsConfigurationSource bean (CorsConfig) answers preflights first.
                .cors(Customizer.withDefaults())
                // 03.09: one shape for every refusal.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(new ProblemDetailsAccessDeniedHandler(problems)))
                // No form login, no HTTP Basic, no logout page: the token is the only way in.
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }
}
