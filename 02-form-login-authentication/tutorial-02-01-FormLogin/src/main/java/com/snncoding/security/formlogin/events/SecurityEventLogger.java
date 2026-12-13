package com.snncoding.security.formlogin.events;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authentication.event.LogoutSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.stereotype.Component;

/**
 * One log line per login, logout and refusal.
 * <p>
 * New in module 02: the line names the kind of login. {@code UsernamePasswordAuthenticationToken} is a login
 * with the form; {@code RememberMeAuthenticationToken} is a browser that came back with its remember-me cookie
 * (02.06). Logouts are logged too (02.05).
 */
@Component
public class SecurityEventLogger {

    private static final Logger log = LoggerFactory.getLogger(SecurityEventLogger.class);

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        log.info("AUTHENTICATION success: user={} via={}", event.getAuthentication().getName(),
                event.getAuthentication().getClass().getSimpleName());
    }

    @EventListener
    public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
        log.info("AUTHENTICATION failure: user={} reason={}",
                event.getAuthentication().getName(), event.getException().getClass().getSimpleName());
    }

    @EventListener
    public void onLogout(LogoutSuccessEvent event) {
        log.info("LOGOUT: user={}", event.getAuthentication().getName());
    }

    @EventListener
    public void onAuthorizationDenied(AuthorizationDeniedEvent<?> event) {
        String target = event.getSource() instanceof HttpServletRequest request
                ? request.getMethod() + " " + request.getRequestURI()
                : String.valueOf(event.getSource());
        log.info("AUTHORIZATION denied: user={} target={}", event.getAuthentication().get().getName(), target);
    }
}
