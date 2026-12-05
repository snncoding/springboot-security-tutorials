package com.snncoding.security.inmemory.config;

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
                title = "Tutorial 01.03 - InMemoryUserDetailsManager",
                version = "1.0",
                description = "Users: alice / alice-password (USER), bob / bob-password (USER, ADMIN), "
                        + "carol / carol-password (disabled). "
                        + "All three are defined in code in an InMemoryUserDetailsManager."),
        security = @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH))
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
public class OpenApiConfig {

    public static final String BASIC_AUTH = "basicAuth";
}
