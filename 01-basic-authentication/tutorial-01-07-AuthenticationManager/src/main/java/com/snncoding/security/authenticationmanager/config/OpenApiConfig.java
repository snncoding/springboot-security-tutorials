package com.snncoding.security.authenticationmanager.config;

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
                title = "Tutorial 01.07 - AuthenticationManager",
                version = "1.0",
                description = "The AuthenticationManager in practice. /api/** is served by the API chain: "
                        + "HTTP Basic, realm \"Bookshop API\", no session, plus POST /api/auth/login, which checks a user "
                        + "name and password from a JSON body. Everything else, including this Swagger UI, is served by "
                        + "the web chain: form login at /login and a session. The API chain and the login endpoint use the "
                        + "AuthenticationManager bean; the web chain has its own manager, which refuses the partner's "
                        + "technical account. Users: alice / alice-password (USER), bob / bob-password (USER, ADMIN), "
                        + "carol / carol-password (disabled), erin / bücher:2026 (USER), partner / partner-password (PARTNER), "
                        + "frank / frank-password (locked)."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
public class OpenApiConfig {

    public static final String BASIC_AUTH = "basicAuth";
}
