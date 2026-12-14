package com.snncoding.security.jwt.events;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.stereotype.Component;

/**
 * One log line per login and per refusal (since 01.02).
 * <p>
 * In module 03 the login events come from {@code POST /api/auth/login} only: requests with a token do not go
 * through the AuthenticationManager. Issued and rejected tokens are logged where they happen
 * ({@code AccessTokenService}, {@code JwtAuthenticationFilter}), with the token id, never the token.
 */
@Component
public class SecurityEventLogger {

    private static final Logger log = LoggerFactory.getLogger(SecurityEventLogger.class);

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        log.info("LOGIN success: user={}", event.getAuthentication().getName());
    }

    @EventListener
    public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
        log.info("LOGIN failed: user={} reason={}",
                event.getAuthentication().getName(), event.getException().getClass().getSimpleName());
    }

    @EventListener
    public void onAuthorizationDenied(AuthorizationDeniedEvent<?> event) {
        String target = event.getSource() instanceof HttpServletRequest request
                ? request.getMethod() + " " + request.getRequestURI()
                : String.valueOf(event.getSource());
        log.info("AUTHORIZATION denied: user={} target={}", event.getAuthentication().get().getName(), target);
    }
}
