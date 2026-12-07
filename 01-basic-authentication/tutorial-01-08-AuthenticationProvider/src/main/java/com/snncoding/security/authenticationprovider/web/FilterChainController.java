package com.snncoding.security.authenticationprovider.web;

import com.snncoding.security.authenticationprovider.web.dto.FilterChainResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.Filter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Shows the security filter chains of this application, in the order FilterChainProxy asks them.
 * Protected by the /api/admin/** rule of the API chain: only bob.
 */
@RestController
@RequestMapping("/api/admin/filter-chains")
@Tag(name = "Filter chains", description = "Look inside FilterChainProxy (admins only)")
public class FilterChainController {

    private final List<SecurityFilterChain> chains;

    /**
     * Spring injects every SecurityFilterChain bean, sorted by @Order: the same order
     * in which FilterChainProxy tries them.
     */
    public FilterChainController(List<SecurityFilterChain> chains) {
        this.chains = chains;
    }

    @GetMapping
    @Operation(summary = "Lists the security filter chains and their filters",
            description = "Rule: hasRole('ADMIN'). The first chain whose matcher matches a request handles it.")
    @ApiResponse(responseCode = "200", description = "Chains returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")
    public List<FilterChainResponse> chains() {
        List<FilterChainResponse> result = new ArrayList<>();
        for (int i = 0; i < chains.size(); i++) {
            SecurityFilterChain chain = chains.get(i);
            List<String> filters = chain.getFilters().stream()
                    .map(Filter::getClass)
                    .map(Class::getSimpleName)
                    .toList();
            result.add(new FilterChainResponse(i + 1, matcher(chain), filters.size(), filters));
        }
        return result;
    }

    private static String matcher(SecurityFilterChain chain) {
        if (chain instanceof DefaultSecurityFilterChain defaultChain) {
            return defaultChain.getRequestMatcher().toString();
        }
        return chain.getClass().getSimpleName();
    }
}
