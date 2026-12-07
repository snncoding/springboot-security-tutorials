package com.snncoding.security.authenticationprovider.apikey;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.util.StringUtils;

/**
 * New in 01.08: turns the {@code X-API-Key} header of a request into an unauthenticated
 * {@link ApiKeyAuthenticationToken}.
 * <p>
 * It only reads, it does not check anything. No header (or an empty one) means "this request does not use an
 * API key": it returns null, and the filter lets the request continue to the next filter (HTTP Basic).
 */
public class ApiKeyAuthenticationConverter implements AuthenticationConverter {

    /** The header the partner's script sends. */
    public static final String HEADER = "X-API-Key";

    @Override
    public Authentication convert(HttpServletRequest request) {
        String key = request.getHeader(HEADER);
        if (!StringUtils.hasText(key)) {
            return null;
        }
        return ApiKeyAuthenticationToken.unauthenticated(key.trim());
    }
}
