package com.snncoding.security.refresh.security;

import com.snncoding.security.refresh.token.AccessTokenVerifier;
import com.snncoding.security.refresh.token.InvalidAccessTokenException;
import com.snncoding.security.refresh.token.InvalidAccessTokenException.Reason;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 03.06 JWT Filter: reads {@code Authorization: Bearer <token>} on every request.
 * <ul>
 *   <li>No Authorization header, or another scheme (Basic): not our business. The request continues
 *       anonymous; the AuthorizationFilter decides whether that is enough.</li>
 *   <li>A Bearer token that verifies: 03.07, the user is put into the {@code SecurityContext} for this request
 *       only, and the request continues.</li>
 *   <li>A Bearer token that does not verify: 03.09, the request ends here with a 401 from the entry point,
 *       even on a public endpoint. A client that sends a broken token must learn about it.</li>
 * </ul>
 * Not a bean: a Filter bean would also be registered by Spring Boot as a servlet filter for every request.
 * SecurityConfig creates it and adds it to the chain.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    /** RFC 6750: the scheme is "Bearer", case-insensitive, followed by one space and the token. */
    static final String BEARER = "Bearer";

    private final AccessTokenVerifier verifier;
    private final AuthenticationEntryPoint entryPoint;

    private SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextRepository securityContextRepository = new RequestAttributeSecurityContextRepository();
    private final WebAuthenticationDetailsSource detailsSource = new WebAuthenticationDetailsSource();

    public JwtAuthenticationFilter(AccessTokenVerifier verifier, AuthenticationEntryPoint entryPoint) {
        this.verifier = verifier;
        this.entryPoint = entryPoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!isBearer(header)) {
            chain.doFilter(request, response);
            return;
        }

        try {
            Jwt jwt = verifier.verify(tokenOf(header));
            JwtAuthentication authentication = JwtAuthentication.of(jwt);
            authentication.setDetails(detailsSource.buildDetails(request));

            // 03.07: a NEW context for this request. Never change the context another thread might share.
            SecurityContext context = securityContextHolderStrategy.createEmptyContext();
            context.setAuthentication(authentication);
            securityContextHolderStrategy.setContext(context);
            // Kept as a request attribute only (for an error dispatch), never in a session.
            securityContextRepository.saveContext(context, request, response);
        }
        catch (InvalidAccessTokenException ex) {
            securityContextHolderStrategy.clearContext();
            // The reason for the client, the detail for the log. Never log the token itself.
            log.info("TOKEN rejected: reason={} detail={} target={} {}", ex.getReason(), ex.getMessage(),
                    request.getMethod(), request.getRequestURI());
            entryPoint.commence(request, response, ex);
            return;
        }

        chain.doFilter(request, response);
    }

    static boolean isBearer(String header) {
        return header != null && header.regionMatches(true, 0, BEARER, 0, BEARER.length())
                && (header.length() == BEARER.length() || header.charAt(BEARER.length()) == ' ');
    }

    /** "Bearer abc.def.ghi" gives "abc.def.ghi". "Bearer" and "Bearer   " give a refusal, not anonymous. */
    static String tokenOf(String header) {
        String token = header.substring(BEARER.length()).trim();
        if (token.isEmpty()) {
            throw new InvalidAccessTokenException(Reason.INVALID, "The Bearer header has no token", null);
        }
        return token;
    }

    /** For tests and for a non-default strategy (module 20). */
    public void setSecurityContextHolderStrategy(SecurityContextHolderStrategy strategy) {
        this.securityContextHolderStrategy = strategy;
    }
}
