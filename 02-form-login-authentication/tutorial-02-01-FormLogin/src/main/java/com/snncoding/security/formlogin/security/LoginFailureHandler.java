package com.snncoding.security.formlogin.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * 02.04 Failure Handler: what happens after a refused login.
 * <ul>
 *   <li>The exact reason (wrong password, disabled, locked, not verified) goes to the LOG, which only the
 *       operators read.</li>
 *   <li>The user sees ONE message for every reason: "Invalid username or password." A different message for
 *       a locked or disabled account would tell an attacker that the account exists, without knowing the
 *       password (the account checks run before the password check).</li>
 *   <li>The typed user name is kept, so the form can show it again. The password is never kept.</li>
 * </ul>
 * Spring's default ({@code SimpleUrlAuthenticationFailureHandler}) redirects to {@code /login?error} and stores
 * the exception in the session; ours stores only the user name.
 */
@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    /** Session attribute read by the login page. */
    public static final String LAST_USERNAME = "LOGIN_LAST_USERNAME";
    public static final String FAILURE_URL = "/login?error";

    private static final Logger log = LoggerFactory.getLogger("com.snncoding.security.formlogin.events.Login");

    private final RedirectStrategy redirectStrategy = new DefaultRedirectStrategy();

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String username = request.getParameter("username");
        log.info("LOGIN failed: user={} reason={}", username, exception.getClass().getSimpleName());
        if (username != null && !username.isBlank()) {
            request.getSession().setAttribute(LAST_USERNAME, username.strip());
        }
        redirectStrategy.sendRedirect(request, response, FAILURE_URL);
    }
}
