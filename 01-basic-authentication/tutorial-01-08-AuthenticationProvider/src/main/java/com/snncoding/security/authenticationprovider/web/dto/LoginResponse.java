package com.snncoding.security.authenticationprovider.web.dto;

import java.util.List;

/**
 * JSON body returned by POST /api/auth/login when the AuthenticationManager accepts the credentials.
 *
 * @param username          the name of the authenticated user, as stored (not as typed)
 * @param authenticated     what {@code Authentication.isAuthenticated()} returns for the result
 * @param authorities       the authorities of the result: roles and the FACTOR_PASSWORD authority
 * @param type              the class of the returned Authentication object
 * @param credentialsErased true when the password was removed from the result
 * @param message           what happened, and what did not happen (no session, no token)
 */
public record LoginResponse(String username, boolean authenticated, List<String> authorities, String type,
                            boolean credentialsErased, String message) {
}
