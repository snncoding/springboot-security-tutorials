package com.snncoding.security.refresh.web;

import com.snncoding.security.refresh.security.JwtAuthentication;
import com.snncoding.security.refresh.web.dto.MeResponse;
import io.swagger.v3.oas.annotations.Operation;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 03.07 SecurityContext Integration: the controllers never read the Authorization header.
 * <p>
 * Spring MVC hands them what the JWT filter put into the SecurityContext: the {@link Authentication}, the
 * principal (the user name) with {@link AuthenticationPrincipal}, and the verified {@link Jwt}.
 */
@RestController
public class MeController {

    @Operation(summary = "Who am I? Read from the SecurityContext, built from the token")
    @GetMapping("/api/me")
    public MeResponse me(Authentication authentication) {
        Jwt token = ((JwtAuthentication) authentication).getToken();
        return new MeResponse(
                authentication.getName(),
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
                authentication.getClass().getSimpleName(),
                token.getId(),
                ((JwtAuthentication) authentication).getSessionId(),
                token.getIssuedAt(),
                token.getExpiresAt());
    }

    /** 03.02 Claims: every claim of the caller's VERIFIED token. */
    @Operation(summary = "The claims of my access token (verified)")
    @GetMapping("/api/me/claims")
    public Map<String, Object> claims(Authentication authentication) {
        return ((JwtAuthentication) authentication).getToken().getClaims();
    }

    /** 03.07: the principal, injected by Spring MVC. For a JwtAuthentication it is the user name. */
    @Operation(summary = "Just my user name, via @AuthenticationPrincipal")
    @GetMapping("/api/me/name")
    public Map<String, String> name(@AuthenticationPrincipal String username) {
        return Map.of("username", username);
    }
}
