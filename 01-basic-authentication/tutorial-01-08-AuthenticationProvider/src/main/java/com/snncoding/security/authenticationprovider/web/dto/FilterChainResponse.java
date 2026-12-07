package com.snncoding.security.authenticationprovider.web.dto;

import java.util.List;

/**
 * One security filter chain as FilterChainProxy sees it: its position, the requests it is
 * responsible for, and the names of its filters in execution order.
 */
public record FilterChainResponse(int position, String matcher, int filterCount, List<String> filters) {
}
