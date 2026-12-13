package com.snncoding.security.formlogin.config;

import com.snncoding.security.formlogin.security.LoginFailureHandler;
import com.snncoding.security.formlogin.security.LoginSuccessHandler;
import com.snncoding.security.formlogin.security.Roles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

/**
 * The security filter chain of the bookshop website: module 02, Form Login, in one place.
 * <ul>
 *   <li>02.01 / 02.02: form login with OUR login page ({@code loginPage("/login")}). The default page that
 *       Spring generates disappears; the filter that checks the form stays.</li>
 *   <li>02.03 / 02.04: our success and failure handlers decide where the browser goes next.</li>
 *   <li>02.05: logout only with POST and a CSRF token; the session and both cookies are removed.</li>
 *   <li>02.06: remember-me with persistent tokens in the database. Pages that change the account need a real
 *       login ({@code fullyAuthenticated()}).</li>
 *   <li>02.07 / 02.08: the users come from the database through {@code JpaUserDetailsService}, the only
 *       UserDetailsService bean. Spring Security finds it without a line of configuration here.</li>
 *   <li>02.09 to 02.11: registration, verification and password reset pages are open to everybody.</li>
 *   <li>02.12: CSRF protection stays ON (the default). Every form carries the token.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    public static final String LOGIN_PAGE = "/login";
    public static final String ACCESS_DENIED_PAGE = "/access-denied";
    public static final String REMEMBER_ME_COOKIE = "remember-me";

    @Bean
    SecurityFilterChain webSecurityFilterChain(HttpSecurity http,
                                               LoginSuccessHandler loginSuccessHandler,
                                               LoginFailureHandler loginFailureHandler,
                                               PersistentTokenRepository persistentTokenRepository,
                                               UserDetailsService userDetailsService,
                                               BookshopProperties properties) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // Public pages, the style sheet, and Spring Boot's error page.
                        .requestMatchers("/", "/css/**", "/favicon.ico", "/error", ACCESS_DENIED_PAGE).permitAll()
                        // The login page WITH its query strings (?error, ?logout, ?verified, ?reset). formLogin's
                        // permitAll() only opens the exact URL /login, plus /login?error when Spring's default
                        // failure URL is used. Our failure handler replaced it (Chapter 10, mistake 3).
                        .requestMatchers(LOGIN_PAGE).permitAll()
                        // 02.09 to 02.11: the account flows of people who cannot log in yet.
                        .requestMatchers("/register/**", "/register", "/verify/**", "/verify",
                                "/password/forgot", "/password/reset").permitAll()
                        // "Who am I?" for scripts and Swagger UI; it answers for anonymous callers too.
                        .requestMatchers("/api/me", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**")
                        .permitAll()
                        // 02.06: changing the password needs a login WITH the password, not a remembered one.
                        .requestMatchers("/account/password").fullyAuthenticated()
                        .requestMatchers("/admin/**").hasRole(Roles.ADMIN)
                        .requestMatchers("/support/**").hasAnyRole(Roles.SUPPORT, Roles.ADMIN)
                        .anyRequest().authenticated())

                // 02.01 / 02.02 / 02.03 / 02.04: form login, with our page and our handlers.
                .formLogin(form -> form
                        .loginPage(LOGIN_PAGE)            // GET /login: our page. POST /login: Spring's filter.
                        .successHandler(loginSuccessHandler)
                        .failureHandler(loginFailureHandler)
                        .permitAll())                     // /login must be open, or nobody could log in

                // 02.05: logout. POST /logout with a CSRF token (the default); GET /logout shows our confirm page.
                .logout(logout -> logout
                        .logoutSuccessUrl(LOGIN_PAGE + "?logout")
                        .deleteCookies("JSESSIONID")      // the remember-me cookie is removed by rememberMe()
                        .permitAll())

                // 02.06: remember-me. A checkbox called "remember-me" on the login form; tokens in the database.
                .rememberMe(remember -> remember
                        .tokenRepository(persistentTokenRepository)
                        .userDetailsService(userDetailsService)
                        .rememberMeCookieName(REMEMBER_ME_COOKIE)
                        .tokenValiditySeconds((int) properties.rememberMeValidity().toSeconds()))

                // A 403 shows a page for people (since 01.09). A missing CSRF token also ends here (02.12).
                .exceptionHandling(exceptions -> exceptions.accessDeniedPage(ACCESS_DENIED_PAGE));

        // 02.12: no .csrf(...) line. CSRF protection is on by default for every POST, PUT, PATCH and DELETE,
        // including POST /login and POST /logout. Thymeleaf adds the hidden _csrf field to every th:action form.
        return http.build();
    }
}
