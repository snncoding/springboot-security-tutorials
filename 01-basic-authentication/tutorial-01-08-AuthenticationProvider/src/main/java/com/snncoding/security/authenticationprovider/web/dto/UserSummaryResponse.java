package com.snncoding.security.authenticationprovider.web.dto;

import java.util.List;

/**
 * JSON body returned by GET /api/admin/users/{username}: what the user store holds about one user.
 * Neither the password nor its hash is part of it; only the name of the storage format.
 *
 * @param username              the stored user name
 * @param authorities           the stored authorities, for example ROLE_USER and ROLE_ADMIN
 * @param passwordFormat        the encoder id of the stored password, for example "bcrypt" or "noop"
 * @param enabled               false for a disabled account (login refused)
 * @param accountNonLocked      false for a locked account (login refused)
 * @param accountNonExpired     false for an expired account (login refused)
 * @param credentialsNonExpired false when the password has expired (login refused)
 */
public record UserSummaryResponse(String username, List<String> authorities, String passwordFormat,
                                  boolean enabled, boolean accountNonLocked, boolean accountNonExpired,
                                  boolean credentialsNonExpired) {
}
