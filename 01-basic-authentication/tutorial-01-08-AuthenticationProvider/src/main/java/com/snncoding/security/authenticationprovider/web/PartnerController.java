package com.snncoding.security.authenticationprovider.web;

import com.snncoding.security.authenticationprovider.web.dto.MessageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The partner company's area of the API. Served by the API chain: HTTP Basic, no session.
 */
@RestController
@RequestMapping("/api/partner")
@Tag(name = "Partner", description = "For the partner's technical account (role PARTNER)")
public class PartnerController {

    @GetMapping("/report")
    @Operation(summary = "The nightly report for the partner", description = "Rule: hasRole('PARTNER').")
    @ApiResponse(responseCode = "200", description = "Report returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    @ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_PARTNER")
    public MessageResponse report() {
        return new MessageResponse("Partner report: 42 orders shipped yesterday.");
    }
}
