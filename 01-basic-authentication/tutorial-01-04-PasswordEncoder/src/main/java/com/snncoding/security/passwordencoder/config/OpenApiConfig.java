package com.snncoding.security.passwordencoder.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Documents the API for Swagger UI.
 * <p>
 * This class does not change security. It only tells Swagger UI that the API expects
 * HTTP Basic credentials, so the "Authorize" button can send them with every request.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Tutorial 01.04 - PasswordEncoder",
                version = "1.0",
                description = "Users: alice / alice-password (USER), bob / bob-password (USER, ADMIN), "
                        + "carol / carol-password (disabled), dave / dave-password (legacy {noop}, upgraded to "
                        + "BCrypt on the first login). Only BCrypt hashes are stored."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
public class OpenApiConfig {

    public static final String BASIC_AUTH = "basicAuth";
}
