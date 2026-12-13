package com.snncoding.security.completeapp.web;

import com.snncoding.security.completeapp.web.dto.MessageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * New in 01.09: the support team's area. Rule: hasAnyRole('SUPPORT', 'ADMIN').
 * <p>
 * The {@link Principal} parameter is the plain Java way to get the caller's name. Spring MVC fills it from
 * the same SecurityContext; it is the Authentication object, seen through the smallest interface.
 */
@RestController
@RequestMapping("/api/support")
@Tag(name = "Support", description = "For the support team (role SUPPORT) and administrators")
public class SupportController {

    @GetMapping("/tickets")
    @Operation(summary = "Lists the open support tickets", description = "Rule: hasAnyRole('SUPPORT', 'ADMIN').")
    @ApiResponse(responseCode = "200", description = "Tickets returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated (problem+json)")
    @ApiResponse(responseCode = "403", description = "Neither ROLE_SUPPORT nor ROLE_ADMIN (problem+json)")
    public MessageResponse tickets(@Parameter(hidden = true) Principal principal) {
        return new MessageResponse("3 open tickets, listed for " + principal.getName() + ".");
    }
}
