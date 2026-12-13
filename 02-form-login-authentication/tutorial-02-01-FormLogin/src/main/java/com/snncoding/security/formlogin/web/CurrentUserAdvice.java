package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.security.Roles;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Puts "who is logged in" into the model of every page, for the navigation bar.
 * <p>
 * Spring MVC resolves the {@link Authentication} parameter from the SecurityContext (01.09). For an anonymous
 * visitor it is null.
 */
@ControllerAdvice
public class CurrentUserAdvice {

    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    @ModelAttribute("loggedIn")
    public boolean loggedIn(Authentication authentication) {
        return authentication != null && trustResolver.isAuthenticated(authentication);
    }

    @ModelAttribute("username")
    public String username(Authentication authentication) {
        return loggedIn(authentication) ? authentication.getName() : null;
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(Authentication authentication) {
        return loggedIn(authentication) && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch((Roles.ROLE_PREFIX + Roles.ADMIN)::equals);
    }
}
