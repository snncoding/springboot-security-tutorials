package com.snncoding.security.completeapp.web;

import com.snncoding.security.completeapp.security.CurrentUser;
import com.snncoding.security.completeapp.security.Roles;
import com.snncoding.security.completeapp.web.dto.AccountResponse;
import com.snncoding.security.completeapp.web.dto.CurrentUserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * New in 01.09: the current caller, read the clean way.
 * <p>
 * No static call to SecurityContextHolder here. Spring MVC hands the controller what the SecurityContext of
 * the request holds:
 * <ul>
 *   <li>an {@link Authentication} parameter: the whole login result (name, principal, authorities);</li>
 *   <li>a {@link CurrentUser} parameter (our meta-annotation for {@code @AuthenticationPrincipal}): only the
 *       principal, already cast to the type we ask for.</li>
 * </ul>
 * Protected by {@code /api/me/** authenticated()}: anonymous callers never get here.
 */
@RestController
@RequestMapping("/api/me")
@Tag(name = "Current user", description = "Who is calling? Read from the SecurityContext")
public class MeController {

    @GetMapping
    @Operation(summary = "Describes the current caller",
            description = "Rule: authenticated(). Works for every login method: HTTP Basic, API key. The "
                    + "principal is a UserDetails for people and a String for API clients.")
    @ApiResponse(responseCode = "200", description = "Caller described")
    @ApiResponse(responseCode = "401", description = "Not authenticated (problem+json)")
    public CurrentUserResponse me(@Parameter(hidden = true) Authentication authentication) {
        var authorities = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted()
                .toList();
        var roles = authorities.stream()
                .filter(authority -> authority.startsWith(Roles.ROLE_PREFIX))
                .map(authority -> authority.substring(Roles.ROLE_PREFIX.length()))
                .toList();
        return new CurrentUserResponse(
                authentication.getName(),
                authentication.getClass().getSimpleName(),
                authentication.getPrincipal().getClass().getSimpleName(),
                roles,
                authorities);
    }

    @GetMapping("/account")
    @Operation(summary = "Shows the stored account of the current user",
            description = "Rule: authenticated(). Reads the UserDetails principal with @CurrentUser. An API "
                    + "client has no UserDetails: the parameter is null and the answer is 404.")
    @ApiResponse(responseCode = "200", description = "Account returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated (problem+json)")
    @ApiResponse(responseCode = "404", description = "The caller is an API client, not a user account")
    public ResponseEntity<?> account(@Parameter(hidden = true) @CurrentUser UserDetails user) {
        if (user == null) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                    "The caller is an API client and has no user account.");
            return ResponseEntity.of(problem).build();
        }
        return ResponseEntity.ok(new AccountResponse(
                user.getUsername(),
                user.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
                user.isEnabled(),
                user.isAccountNonLocked()));
    }
}
