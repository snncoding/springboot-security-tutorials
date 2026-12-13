package com.snncoding.security.completeapp.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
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
 * This class does not change security. It only tells Swagger UI that the API accepts
 * HTTP Basic credentials or an API key, so the "Authorize" button can send them with every request.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Tutorial 01.09 - Complete App",
                version = "1.0",
                description = "The complete application of module 01 (Basic Authentication). /api/** is served by the API "
                        + "chain: an API key in the X-API-Key header or HTTP Basic (realm \"Bookshop API\"), no session, plus "
                        + "POST /api/auth/login. Every 401 and 403 of the API is an application/problem+json body. "
                        + "GET /api/me shows the current caller as the SecurityContext holds it. Everything else, including "
                        + "this Swagger UI, is served by the web chain: form login at /login and a session. "
                        + "API key of the partner's report script: bks_reports_5f1c9a7e2d4b8036 (PARTNER); revoked key: "
                        + "bks_reports_2025a1b2c3d4e5f6. Users: alice / alice-password (USER), bob / bob-password (USER, ADMIN, "
                        + "authority REPORT_EXPORT), dave / dave-password (SUPPORT), carol / carol-password (disabled), "
                        + "erin / bücher:2026 (USER), partner / partner-password (PARTNER), frank / frank-password (locked)."),
        security = {@SecurityRequirement(name = OpenApiConfig.BASIC_AUTH),
                @SecurityRequirement(name = OpenApiConfig.API_KEY)})
@SecurityScheme(name = OpenApiConfig.BASIC_AUTH, type = SecuritySchemeType.HTTP, scheme = "basic")
// Since 01.08: Swagger UI's "Authorize" dialog also offers the X-API-Key header.
@SecurityScheme(name = OpenApiConfig.API_KEY, type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.HEADER,
        paramName = "X-API-Key")
public class OpenApiConfig {

    public static final String BASIC_AUTH = "basicAuth";
    public static final String API_KEY = "apiKey";
}
