package com.snncoding.security.completeapp.errors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * New in 01.09: the one place that answers "401 Unauthorized" on the API chain.
 * <p>
 * Spring Security calls an {@link AuthenticationEntryPoint} when a request must be authenticated and is not:
 * <ul>
 *   <li>an anonymous caller reaches a protected endpoint (the ExceptionTranslationFilter calls it with an
 *       {@link InsufficientAuthenticationException});</li>
 *   <li>a Basic header is wrong (the BasicAuthenticationFilter calls it with the reason);</li>
 *   <li>an API key is wrong (the API key filter's failure handler calls it, see SecurityConfig).</li>
 * </ul>
 * Before 01.09 these three cases gave three different answers. Now they share one: a problem+json body and
 * the HTTP Basic challenge.
 * <p>
 * The body tells the caller WHETHER credentials were missing or refused, never WHY they were refused: a
 * locked account and a wrong password must look the same, or the API tells an attacker which accounts exist.
 * <p>
 * Not a bean on purpose: it is created in SecurityConfig for the API chain only. The web chain keeps its
 * own entry point, the redirect to the login page.
 */
public class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {

    static final String MISSING = "Authentication is required. Send an HTTP Basic header or an X-API-Key header.";
    static final String REFUSED = "The credentials were refused.";
    static final String XML_HTTP_REQUEST = "XMLHttpRequest";

    private final ProblemResponses problems;
    private final String realm;

    public ProblemDetailsAuthenticationEntryPoint(ProblemResponses problems, String realm) {
        this.problems = problems;
        this.realm = realm;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        // The same challenge as BasicAuthenticationEntryPoint, so HTTP clients still know how to log in.
        // Not for script calls from a browser (X-Requested-With: XMLHttpRequest): the challenge would make
        // the browser open its own login dialog. Spring's default for HTTP Basic does the same (01.05).
        if (!XML_HTTP_REQUEST.equals(request.getHeader("X-Requested-With"))) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"" + realm + "\", charset=\"UTF-8\"");
        }
        String detail = authException instanceof InsufficientAuthenticationException ? MISSING : REFUSED;
        problems.write(request, response, HttpStatus.UNAUTHORIZED, detail);
    }
}
