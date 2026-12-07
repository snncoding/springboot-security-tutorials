package com.snncoding.security.authenticationprovider.web.dto;

import java.util.List;

/**
 * JSON body returned by GET /api/public/whoami: what Spring Security knows about the caller.
 *
 * @param name          the principal name, "anonymousUser" for anonymous callers
 * @param authenticated true for a real login, false for an anonymous caller
 * @param authorities   the granted authorities, for example ROLE_USER or ROLE_ANONYMOUS
 * @param type          the simple class name of the Authentication object
 */
public record CallerResponse(String name, boolean authenticated, List<String> authorities, String type) {
}
