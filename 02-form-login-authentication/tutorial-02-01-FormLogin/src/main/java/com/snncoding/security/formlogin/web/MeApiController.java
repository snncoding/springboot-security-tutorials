package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.web.dto.MeResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * "Who am I in this browser session?" as JSON. Open to everybody: for an anonymous visitor it says so.
 * <p>
 * Used by the Postman collection and the tests to see the effect of a login, a remember-me cookie or a
 * logout without reading HTML.
 */
@RestController
@Tag(name = "Session", description = "The login state of the current browser session")
public class MeApiController {

    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    @GetMapping("/api/me")
    @Operation(summary = "Shows who is logged in, and how",
            description = "authenticationType is UsernamePasswordAuthenticationToken after a form login and "
                    + "RememberMeAuthenticationToken after a login with the remember-me cookie.")
    public MeResponse me(Authentication authentication) {
        if (authentication == null || !trustResolver.isAuthenticated(authentication)) {
            return new MeResponse(false, null, null, false, List.of());
        }
        return new MeResponse(true,
                authentication.getName(),
                authentication.getClass().getSimpleName(),
                trustResolver.isRememberMe(authentication),
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList());
    }
}
