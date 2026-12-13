package com.snncoding.security.completeapp.report;

import com.snncoding.security.completeapp.security.CurrentCaller;
import org.springframework.stereotype.Service;

/**
 * New in 01.09: the reports, written for the caller who asked for them.
 * <p>
 * A service has no HTTP request in its method signature, so it cannot receive an {@code Authentication}
 * parameter from Spring MVC. It asks {@link CurrentCaller}, which reads the SecurityContext of the current
 * thread. This answers the teaser of 01.08: the partner report now names the client that asked for it.
 */
@Service
public class ReportService {

    private final CurrentCaller currentCaller;

    public ReportService(CurrentCaller currentCaller) {
        this.currentCaller = currentCaller;
    }

    public String partnerReport() {
        return "Partner report for " + currentCaller.name() + ": 42 orders shipped yesterday.";
    }

    public String orderExport() {
        return "Order export for " + currentCaller.name() + ": 42 orders, CSV ready.";
    }
}
