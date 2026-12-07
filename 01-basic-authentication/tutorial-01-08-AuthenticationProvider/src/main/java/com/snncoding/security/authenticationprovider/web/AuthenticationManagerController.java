package com.snncoding.security.authenticationprovider.web;

import com.snncoding.security.authenticationprovider.inspect.AuthenticationManagerInspector;
import com.snncoding.security.authenticationprovider.web.dto.AuthenticationManagerResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Shows which AuthenticationManager checks the passwords. Protected by the /api/admin/** rule: only bob.
 */
@RestController
@RequestMapping("/api/admin/authentication-manager")
@Tag(name = "Authentication manager", description = "Look inside the AuthenticationManager (admins only)")
public class AuthenticationManagerController {

    private final AuthenticationManagerInspector inspector;

    public AuthenticationManagerController(AuthenticationManagerInspector inspector) {
        this.inspector = inspector;
    }

    @GetMapping
    @Operation(summary = "Shows the AuthenticationManager bean and the manager each login filter calls",
            description = "Rule: hasRole('ADMIN'). The same id means the same object.")
    @ApiResponse(responseCode = "200", description = "Managers described")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_ADMIN")
    public AuthenticationManagerResponse managers() {
        return new AuthenticationManagerResponse(inspector.bean(), inspector.chains());
    }
}
