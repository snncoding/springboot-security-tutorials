package com.snncoding.security.completeapp.current;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.completeapp.ApiKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * New in 01.09: GET /api/me and GET /api/me/account read the current caller from the SecurityContext.
 * The same endpoint, three logins, three different principals.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CurrentUserTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aPasswordLoginHasAUserDetailsPrincipal() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("alice", "alice-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("alice"))
                .andExpect(jsonPath("$.authenticationType").value("UsernamePasswordAuthenticationToken"))
                .andExpect(jsonPath("$.principalType").value("User"))
                .andExpect(jsonPath("$.roles", contains("USER")))
                .andExpect(jsonPath("$.authorities", contains("FACTOR_PASSWORD", "ROLE_USER")));
    }

    @Test
    void anApiKeyLoginHasAStringPrincipal() throws Exception {
        mockMvc.perform(get("/api/me").header(ApiKeys.HEADER, ApiKeys.REPORTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("partner-reports"))
                .andExpect(jsonPath("$.authenticationType").value("ApiKeyAuthenticationToken"))
                .andExpect(jsonPath("$.principalType").value("String"))
                .andExpect(jsonPath("$.roles", contains("PARTNER")));
    }

    @Test
    void rolesAreTheAuthoritiesWithTheRolePrefixAndNothingElse() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("bob", "bob-password")))
                .andExpect(jsonPath("$.roles", contains("ADMIN", "USER")))
                .andExpect(jsonPath("$.authorities",
                        contains("FACTOR_PASSWORD", "REPORT_EXPORT", "ROLE_ADMIN", "ROLE_USER")));
    }

    @Test
    void anonymousCallersNeverReachTheController() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void currentUserGivesTheStoredUserDetails() throws Exception {
        // The principal is the UserDetails that the UserDetailsService returned: no FACTOR_PASSWORD here,
        // that authority belongs to the Authentication, not to the stored user.
        mockMvc.perform(get("/api/me/account").with(httpBasic("bob", "bob-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("bob"))
                .andExpect(jsonPath("$.authorities", contains("REPORT_EXPORT", "ROLE_ADMIN", "ROLE_USER")));
    }

    @Test
    void currentUserIsNullForAnApiClient() throws Exception {
        // The principal is a String; it does not fit a UserDetails parameter, so the parameter is null.
        mockMvc.perform(get("/api/me/account").header(ApiKeys.HEADER, ApiKeys.REPORTS))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("The caller is an API client and has no user account."));
    }

    @Test
    void theServiceLayerSeesTheSameCaller() throws Exception {
        // PartnerController -> ReportService -> CurrentCaller -> SecurityContextHolder.
        mockMvc.perform(get("/api/partner/report").header(ApiKeys.HEADER, ApiKeys.REPORTS))
                .andExpect(jsonPath("$.message")
                        .value("Partner report for partner-reports: 42 orders shipped yesterday."));
        mockMvc.perform(get("/api/partner/report").with(httpBasic("partner", "partner-password")))
                .andExpect(jsonPath("$.message")
                        .value("Partner report for partner: 42 orders shipped yesterday."));
    }

    @Test
    void thePrincipalParameterCarriesTheSameName() throws Exception {
        mockMvc.perform(get("/api/support/tickets").with(httpBasic("dave", "dave-password")))
                .andExpect(jsonPath("$.message").value("3 open tickets, listed for dave."));
    }
}
