package com.snncoding.security.formlogin.web.dto;

import java.util.List;

/**
 * The answer of GET /api/me.
 *
 * @param authenticated      false for an anonymous visitor
 * @param username           the logged-in user, or null
 * @param authenticationType the class of the Authentication: how the user logged in
 * @param rememberMe         true if the login came from the remember-me cookie (02.06)
 * @param authorities        roles and authorities, sorted
 */
public record MeResponse(boolean authenticated, String username, String authenticationType, boolean rememberMe,
                         List<String> authorities) {
}
