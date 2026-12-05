package com.snncoding.security.filterchain.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Documents the API for Swagger UI.
 * <p>
 * Swagger UI itself is served by the web chain (form login); the API calls it makes go to the
 * API chain and carry the HTTP Basic header set with "Authorize".
 * <p>
 * This class does not change security. It only tells Swagger UI that the API expects
 * HTTP Basic credentials, so the "Authorize" button can send them with every request.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Tutorial 01.06 - SecurityFilterChain",
                version = "1.0",
                description = "Two security filter chains. /api/** is served by the API chain: HTTP Basic, realm "
                        + "\"Bookshop API\", no session. Everything else, including this Swagger UI, is served by the web "
                        + "chain: form login at /login and a session. Users: alice / alice-password (USER), "
                        + "bob / bob-password (USER, ADMIN), carol / carol-password (disabled), erin / bücher:2026 (USER), "
                        + "partner / partner-password (PARTNER)."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
public class OpenApiConfig {

    public static final String BASIC_AUTH = "basicAuth";
}
