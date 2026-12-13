package com.snncoding.security.completeapp.errors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;

/**
 * New in 01.09: the one place that answers "403 Forbidden" on the API chain.
 * <p>
 * Spring Security calls an {@link AccessDeniedHandler} when the caller IS authenticated but may not do what
 * it asks: the AuthorizationFilter refused the request, or the CsrfFilter found no valid CSRF token on a
 * POST. (An anonymous caller never reaches this handler: for it a denial means "log in first", which is the
 * entry point's job.)
 * <p>
 * The body names the reason category, never the rule: "you lack ROLE_ADMIN" would describe our security
 * configuration to anybody who asks.
 */
public class ProblemDetailsAccessDeniedHandler implements AccessDeniedHandler {

    static final String FORBIDDEN = "You are not allowed to access this resource.";
    static final String CSRF = "The request has no valid CSRF token.";

    private final ProblemResponses problems;

    public ProblemDetailsAccessDeniedHandler(ProblemResponses problems) {
        this.problems = problems;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        String detail = accessDeniedException instanceof CsrfException ? CSRF : FORBIDDEN;
        problems.write(request, response, HttpStatus.FORBIDDEN, detail);
    }
}
