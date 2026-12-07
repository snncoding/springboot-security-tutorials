package com.snncoding.security.authenticationprovider.web.dto;

import java.util.List;

/**
 * JSON body of GET /api/admin/authentication-manager: the AuthenticationManager bean and,
 * for every chain, the manager its login filter calls.
 */
public record AuthenticationManagerResponse(ManagerResponse bean, List<ChainManagerResponse> chains) {
}
