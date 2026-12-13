package com.snncoding.security.completeapp.web.dto;

import java.util.List;

/**
 * New in 01.09: JSON body of GET /api/me, the current caller as the SecurityContext holds it.
 *
 * @param name               {@code Authentication.getName()}: the user name or the API client id
 * @param authenticationType the class of the Authentication object: which provider created it
 * @param principalType      the class of {@code getPrincipal()}: a UserDetails for people, a String for API keys
 * @param roles              the authorities that start with ROLE_, without the prefix
 * @param authorities        every granted authority, as Spring Security sees it
 */
public record CurrentUserResponse(String name, String authenticationType, String principalType,
                                  List<String> roles, List<String> authorities) {
}
