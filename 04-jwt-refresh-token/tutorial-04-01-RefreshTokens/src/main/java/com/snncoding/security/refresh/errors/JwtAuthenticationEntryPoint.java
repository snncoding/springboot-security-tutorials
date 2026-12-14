package com.snncoding.security.refresh.errors;

import com.snncoding.security.refresh.token.InvalidAccessTokenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * 03.09 Error Handling: the one place that answers "401 Unauthorized".
 * <p>
 * Two situations, two answers, as RFC 6750 (Bearer Token Usage) describes them:
 * <ul>
 *   <li>No token: the ExceptionTranslationFilter calls this entry point when an anonymous request reaches a
 *       protected endpoint. The answer is the bare challenge {@code WWW-Authenticate: Bearer}: "send a token".</li>
 *   <li>A refused token: the JWT filter calls it with an {@link InvalidAccessTokenException}. The answer adds
 *       {@code error="invalid_token"} and a short {@code error_description}: "expired" or "invalid".</li>
 * </ul>
 * The body is problem+json with the same text. The real detail (which claim, which signature) is only logged.
 */
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    public static final String REALM = "bookshop";
    static final String MISSING = "Authentication is required. Send an access token: Authorization: Bearer <token>";

    private final ProblemResponses problems;

    public JwtAuthenticationEntryPoint(ProblemResponses problems) {
        this.problems = problems;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        if (authException instanceof InvalidAccessTokenException invalid) {
            String description = invalid.getReason().description();
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"" + REALM
                    + "\", error=\"invalid_token\", error_description=\"" + description + "\"");
            problems.write(request, response, HttpStatus.UNAUTHORIZED, description);
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"" + REALM + "\"");
        problems.write(request, response, HttpStatus.UNAUTHORIZED, MISSING);
    }
}
