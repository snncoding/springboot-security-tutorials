package com.snncoding.security.authenticationprovider.web.dto;

/**
 * The login filter of one security filter chain and the AuthenticationManager it calls.
 *
 * @param chain      the position of the chain (1 = asked first)
 * @param filter     the login filter, for example BasicAuthenticationFilter
 * @param sameAsBean true when the filter calls the AuthenticationManager bean itself
 * @param manager    the manager the filter calls
 */
public record ChainManagerResponse(int chain, String filter, boolean sameAsBean, ManagerResponse manager) {
}
