package com.snncoding.security.refresh.errors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Since 01.09: the one place that answers "403 Forbidden".
 * <p>
 * With tokens a 403 means: the token is genuine and not expired, but its roles do not allow this endpoint.
 * A new token will not help (unless the roles change); that is why it is a 403 and not a 401.
 */
public class ProblemDetailsAccessDeniedHandler implements AccessDeniedHandler {

    static final String DETAIL = "You are authenticated, but you may not access this resource.";

    private final ProblemResponses problems;

    public ProblemDetailsAccessDeniedHandler(ProblemResponses problems) {
        this.problems = problems;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        problems.write(request, response, HttpStatus.FORBIDDEN, DETAIL);
    }
}
