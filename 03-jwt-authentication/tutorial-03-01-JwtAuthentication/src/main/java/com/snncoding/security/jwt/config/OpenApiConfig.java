package com.snncoding.security.jwt.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI for the bookshop API, with an "Authorize" button for the access token.
 * <p>
 * Call {@code POST /api/auth/login} first, copy {@code access_token} from the answer, click "Authorize" and paste
 * it. Swagger UI then sends {@code Authorization: Bearer <token>} with every request.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Tutorial 03.01 - JWT Authentication",
                version = "1.0",
                description = "The bookshop API of module 03: log in once with POST /api/auth/login, then send the "
                        + "access token as 'Authorization: Bearer <token>'. Users: alice / alice-password (USER), "
                        + "bob / bob-password (USER, ADMIN), dave / dave-password (SUPPORT), "
                        + "erin / bücher:2026 (USER), carol / carol-password (disabled), "
                        + "frank / frank-password (locked), gina / gina-password (email not verified)."),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
