package com.snncoding.security.completeapp.web;

import com.snncoding.security.completeapp.report.ReportService;
import com.snncoding.security.completeapp.web.dto.MessageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The partner company's area of the API. Served by the API chain: API key or HTTP Basic, no session.
 * <p>
 * New in 01.09: the report names the caller. The controller does not read the caller itself; the
 * {@link ReportService} does, through the SecurityContext.
 */
@RestController
@RequestMapping("/api/partner")
@Tag(name = "Partner", description = "For the partner's script (role PARTNER)")
public class PartnerController {

    private final ReportService reportService;

    public PartnerController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/report")
    @Operation(summary = "The nightly report for the partner", description = "Rule: hasRole('PARTNER').")
    @ApiResponse(responseCode = "200", description = "Report returned")
    @ApiResponse(responseCode = "401", description = "Not authenticated (problem+json)")
    @ApiResponse(responseCode = "403", description = "Authenticated, but without ROLE_PARTNER (problem+json)")
    public MessageResponse report() {
        return new MessageResponse(reportService.partnerReport());
    }
}
