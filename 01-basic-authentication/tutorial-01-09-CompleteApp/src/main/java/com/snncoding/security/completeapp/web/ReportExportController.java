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
 * New in 01.09: an endpoint protected by an authority that is not a role.
 * Rule: hasAuthority('REPORT_EXPORT'). Only bob holds it; being ADMIN is not enough by itself.
 */
@RestController
@RequestMapping("/api/reports")
@Tag(name = "Reports", description = "Needs the authority REPORT_EXPORT")
public class ReportExportController {

    private final ReportService reportService;

    public ReportExportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/export")
    @Operation(summary = "Prepares the order export", description = "Rule: hasAuthority('REPORT_EXPORT').")
    @ApiResponse(responseCode = "200", description = "Export prepared")
    @ApiResponse(responseCode = "401", description = "Not authenticated (problem+json)")
    @ApiResponse(responseCode = "403", description = "Without the authority REPORT_EXPORT (problem+json)")
    public MessageResponse export() {
        return new MessageResponse(reportService.orderExport());
    }
}
