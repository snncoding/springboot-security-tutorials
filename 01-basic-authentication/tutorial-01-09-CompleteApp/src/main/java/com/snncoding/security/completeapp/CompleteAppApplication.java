package com.snncoding.security.completeapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.09, the complete application of module 01.
 * <p>
 * Everything from 01.01 to 01.08 stays: two filter chains, hand-built AuthenticationManagers, HTTP Basic,
 * form login, a JSON login endpoint and API keys. New in this step:
 * <ul>
 *   <li>the SecurityContext and the current user: {@code GET /api/me}, {@code @CurrentUser} and the
 *       {@link com.snncoding.security.completeapp.security.CurrentCaller} service;</li>
 *   <li>roles and authorities: a support role, an authority that is not a role;</li>
 *   <li>one JSON answer for every 401 ({@code AuthenticationEntryPoint}) and every 403
 *       ({@code AccessDeniedHandler}) of the API;</li>
 *   <li>tests written with spring-security-test.</li>
 * </ul>
 */
@SpringBootApplication
public class CompleteAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(CompleteAppApplication.class, args);
    }
}
