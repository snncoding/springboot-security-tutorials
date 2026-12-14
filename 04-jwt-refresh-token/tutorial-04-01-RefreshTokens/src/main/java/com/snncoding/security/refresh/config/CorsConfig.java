package com.snncoding.security.refresh.config;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * 03.10 CSRF and CORS for Stateless APIs: the CORS rules of the API.
 * <p>
 * A browser runs the JavaScript of {@code http://localhost:5173} and refuses to give it the answer of
 * {@code http://localhost:8080} unless the API says "this origin may read me" (the same-origin policy). For a
 * request with an {@code Authorization} header the browser first asks with a preflight ({@code OPTIONS}).
 * <p>
 * {@code http.cors(withDefaults())} in SecurityConfig finds this bean and puts a {@code CorsFilter} in front of
 * the authentication filters, so the preflight (which never carries a token) is answered before anybody asks
 * for one. The full topic is module 16.
 */
@Configuration
public class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration api = new CorsConfiguration();
        api.setAllowedOrigins(properties.allowedOrigins());
        api.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        // The SPA sends the token in this header, and JSON bodies.
        api.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
        // Lets the SPA's JavaScript read WHY a 401 happened (error_description="The access token expired").
        api.setExposedHeaders(List.of(HttpHeaders.WWW_AUTHENTICATE));
        // No cookies: the token travels in a header the JavaScript sets itself.
        api.setAllowCredentials(false);
        api.setMaxAge(properties.maxAge());

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", api);
        return source;
    }
}
