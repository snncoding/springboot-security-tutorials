package com.snncoding.security.completeapp.current;

import static org.assertj.core.api.Assertions.assertThat;

import com.snncoding.security.completeapp.report.ReportService;
import com.snncoding.security.completeapp.security.CurrentCaller;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;

/**
 * New in 01.09: the service layer reads the caller from the SecurityContextHolder, so a test can set the
 * caller without any HTTP request. {@code @WithMockUser} puts a ready-made, authenticated user into the
 * SecurityContext before the test method runs and removes it afterwards.
 */
@SpringBootTest
class CurrentCallerTests {

    @Autowired
    private CurrentCaller currentCaller;

    @Autowired
    private ReportService reportService;

    @Test
    @WithMockUser(username = "partner-reports", roles = "PARTNER")
    void theReportNamesTheCallerFromTheSecurityContext() {
        assertThat(reportService.partnerReport())
                .isEqualTo("Partner report for partner-reports: 42 orders shipped yesterday.");
    }

    @Test
    @WithMockUser(username = "bob", authorities = {"ROLE_ADMIN", "REPORT_EXPORT"})
    void rolesAndAuthoritiesAreReadFromTheSameList() {
        assertThat(currentCaller.isLoggedIn()).isTrue();
        assertThat(currentCaller.hasRole("ADMIN")).isTrue();
        assertThat(currentCaller.hasAuthority("REPORT_EXPORT")).isTrue();
        assertThat(currentCaller.hasRole("REPORT_EXPORT")).isFalse();
    }

    @Test
    @WithAnonymousUser
    void anAnonymousCallerIsNotLoggedIn() {
        assertThat(currentCaller.isLoggedIn()).isFalse();
        assertThat(currentCaller.name()).isEqualTo("anonymous");
    }

    @Test
    void outsideARequestThereIsNoCaller() {
        // No annotation, no request: the SecurityContext of this thread is empty.
        assertThat(currentCaller.authentication()).isNull();
        assertThat(currentCaller.isLoggedIn()).isFalse();
    }
}
