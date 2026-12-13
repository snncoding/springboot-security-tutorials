package com.snncoding.security.formlogin.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

/**
 * Documents the one JSON endpoint of the website, {@code GET /api/me}, for Swagger UI.
 * <p>
 * The pages and forms are not part of the OpenAPI document: they are HTML for people. Swagger UI runs in the
 * same browser session as the website, so after a login on /login it shows who you are.
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Tutorial 02.01 - Form Login",
        version = "1.0",
        description = "The bookshop website of module 02: form login at /login, a session cookie, remember-me, "
                + "users in a database. Log in at /login first, then call GET /api/me here. "
                + "Users: alice / alice-password (USER), bob / bob-password (USER, ADMIN), dave / dave-password "
                + "(SUPPORT), erin / bücher:2026 (USER), carol / carol-password (disabled), frank / frank-password "
                + "(locked), gina / gina-password (email not verified)."))
public class OpenApiConfig {
}
