package com.snncoding.security.authenticationmanager.web;

import com.snncoding.security.authenticationmanager.web.dto.CallerResponse;
import com.snncoding.security.authenticationmanager.web.dto.MessageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Four endpoints, four access levels, unchanged since tutorial 01.02.
 * The controller itself contains no security checks:
 * every decision is taken by the security filters before a method here is called.
 */
@RestController
@RequestMapping("/api")
@Tag(name = "Access levels", description = "One endpoint per authorization rule")
public class AccessController {

    @GetMapping("/public/whoami")
    @Operation(summary = "Shows what Spring Security knows about the caller",
            description = "Open to everybody. Without credentials you are 'anonymousUser' with ROLE_ANONYMOUS. "
                    + "Wrong credentials still fail with 401: authentication runs before authorization.")
    @ApiResponse(responseCode = "200", description = "Caller described")
    @ApiResponse(responseCode = "401", description = "Credentials were sent but are wrong")
    public CallerResponse whoAmI() {
        // A first look at the SecurityContext. Tutorials 01.09 and 01.10 cover it in depth.
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean realLogin = !(authentication instanceof AnonymousAuthenticationToken);
        return new CallerResponse(
                authentication.getName(),
                realLogin && authentication.isAuthenticated(),
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList(),
                authentication.getClass().getSimpleName());
    }

    @GetMapping("/hello")
    @Operation(summary = "Greets any authenticated caller", description = "Rule: authenticated().")
    @ApiResponse(responseCode = "200", description = "Greeting returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    public MessageResponse hello() {
        return new MessageResponse("Hello, you are authenticated!");
    }

    @GetMapping("/user/profile")
    @Operation(summary = "Returns the profile page of a user",
            description = "Rule: hasRole('USER'). alice and bob get 200.")
    @ApiResponse(responseCode = "200", description = "Profile returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_USER")
    public MessageResponse profile() {
        return new MessageResponse("Your profile: you have the role USER.");
    }

    @GetMapping("/admin/report")
    @Operation(summary = "Returns an admin report",
            description = "Rule: hasRole('ADMIN'). bob gets 200, alice gets 403.")
    @ApiResponse(responseCode = "200", description = "Report returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")
    public MessageResponse adminReport() {
        return new MessageResponse("Admin report: 42 new orders today.");
    }
}
