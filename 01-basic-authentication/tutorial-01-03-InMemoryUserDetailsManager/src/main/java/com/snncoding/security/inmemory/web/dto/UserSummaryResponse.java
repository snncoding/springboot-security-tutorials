package com.snncoding.security.inmemory.web.dto;

import java.util.List;

/**
 * JSON body returned by GET /api/admin/users/{username}: what the user store holds about one user.
 * The password is deliberately NOT part of it.
 *
 * @param username              the stored user name
 * @param authorities           the stored authorities, for example ROLE_USER and ROLE_ADMIN
 * @param enabled               false for a disabled account (login refused)
 * @param accountNonLocked      false for a locked account (login refused)
 * @param accountNonExpired     false for an expired account (login refused)
 * @param credentialsNonExpired false when the password has expired (login refused)
 */
public record UserSummaryResponse(String username, List<String> authorities, boolean enabled,
                                  boolean accountNonLocked, boolean accountNonExpired,
                                  boolean credentialsNonExpired) {
}
