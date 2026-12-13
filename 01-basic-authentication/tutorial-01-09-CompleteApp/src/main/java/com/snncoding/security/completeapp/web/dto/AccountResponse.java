package com.snncoding.security.completeapp.web.dto;

import java.util.List;

/**
 * New in 01.09: JSON body of GET /api/me/account, read from the UserDetails principal.
 *
 * @param username    the stored user name, as the UserDetailsService returned it
 * @param authorities the authorities stored for the user
 * @param enabled     the account flags of 01.07; always true here, or the login would have failed
 * @param accountNonLocked see enabled
 */
public record AccountResponse(String username, List<String> authorities, boolean enabled, boolean accountNonLocked) {
}
