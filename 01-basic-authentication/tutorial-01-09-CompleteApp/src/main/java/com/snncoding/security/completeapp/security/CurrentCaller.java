package com.snncoding.security.completeapp.security;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * New in 01.09: the current caller, for code that is not a controller.
 * <p>
 * Controllers get the caller as a parameter ({@code Authentication}, {@code Principal}, {@link CurrentUser}).
 * A service has no request parameters, so it asks the {@link SecurityContextHolder}: the SecurityContext of
 * the thread that is handling the current request.
 * <p>
 * Wrapping the static call in a bean keeps it in one place and lets tests replace it.
 */
@Component
public class CurrentCaller {

    /** The Authentication of the current request, or null outside a request. */
    public Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /** True for a real login, false for anonymous callers and outside a request. */
    public boolean isLoggedIn() {
        Authentication authentication = authentication();
        return authentication != null
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.isAuthenticated();
    }

    /** The name of the caller: a user name, an API client id, or "anonymousUser". */
    public String name() {
        Authentication authentication = authentication();
        return authentication == null ? "nobody" : authentication.getName();
    }

    /** True if the caller holds the role (written without the ROLE_ prefix). */
    public boolean hasRole(String role) {
        return hasAuthority(Roles.ROLE_PREFIX + role);
    }

    /** True if the caller holds the authority (written in full). */
    public boolean hasAuthority(String authority) {
        Authentication authentication = authentication();
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority::equals);
    }
}
