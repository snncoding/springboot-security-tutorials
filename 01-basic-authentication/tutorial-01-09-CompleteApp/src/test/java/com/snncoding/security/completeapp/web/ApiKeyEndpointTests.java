package com.snncoding.security.completeapp.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static com.snncoding.security.completeapp.ApiKeys.FOREIGN;
import static com.snncoding.security.completeapp.ApiKeys.HEADER;
import static com.snncoding.security.completeapp.ApiKeys.REPORTS;
import static com.snncoding.security.completeapp.ApiKeys.REVOKED;
import static com.snncoding.security.completeapp.ApiKeys.UNKNOWN;
import static com.snncoding.security.completeapp.BasicAuth.alice;
import static com.snncoding.security.completeapp.BasicAuth.partner;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * New in 01.08: the Behaviour Matrix of the API key, through the real filters.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiKeyEndpointTests {

    @Autowired
    private MockMvc mockMvc;

    // ---- A valid key ------------------------------------------------------------------------------

    @Test
    void theScriptReadsThePartnerReportWithItsKey() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HEADER, REPORTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("Partner report")));
    }

    @Test
    void theKeyMakesTheCallerTheClientWithItsRole() throws Exception {
        mockMvc.perform(get("/api/public/whoami").header(HEADER, REPORTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("partner-reports"))
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.authorities.length()").value(1))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_PARTNER"))
                .andExpect(jsonPath("$.type").value("ApiKeyAuthenticationToken"));
    }

    @Test
    void theKeyCountsAsAuthenticated() throws Exception {
        mockMvc.perform(get("/api/hello").header(HEADER, REPORTS))
                .andExpect(status().isOk());
    }

    @Test
    void aValidKeyStillGets403WhereItsRoleIsNotEnough() throws Exception {
        // Authentication succeeded; authorization says no (01.02).
        mockMvc.perform(get("/api/user/profile").header(HEADER, REPORTS))
                .andExpect(status().isForbidden());
    }

    // ---- Rejected keys: 401 written by the entry point (since 01.09), the same as a wrong Basic header ----

    @Test
    void anUnknownKeyGets401FromTheEntryPoint() throws Exception {
        // 01.08: an empty body and no challenge. 01.09: the failure handler calls the API's entry point.
        mockMvc.perform(get("/api/partner/report").header(HEADER, UNKNOWN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(jsonPath("$.detail").value("The credentials were refused."));
    }

    @Test
    void aRevokedKeyGets401() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HEADER, REVOKED))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The credentials were refused."));
    }

    @Test
    void aKeyNobodyUnderstandsGets401() throws Exception {
        // Our provider abstains, no other provider supports API keys: ProviderNotFoundException.
        mockMvc.perform(get("/api/partner/report").header(HEADER, FOREIGN))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The credentials were refused."));
    }

    @Test
    void aWrongKeyFailsEvenOnAPublicEndpoint() throws Exception {
        // Authentication runs before authorization, exactly as for a wrong Basic password (01.05).
        mockMvc.perform(get("/api/public/whoami").header(HEADER, UNKNOWN))
                .andExpect(status().isUnauthorized());
    }

    // ---- No key: the request goes on to HTTP Basic ---------------------------------------------------

    @Test
    void anEmptyHeaderCountsAsNoKey() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HEADER, "  "))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic realm=\"Bookshop API\"")));
    }

    @Test
    void thePartnerPasswordStillWorksDuringTheMigration() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HttpHeaders.AUTHORIZATION, partner()))
                .andExpect(status().isOk());
    }

    @Test
    void theKeyIsCheckedFirstAndAWrongKeyIsNotRescuedByBasic() throws Exception {
        // The API key filter runs before BasicAuthenticationFilter and stops the request on failure.
        mockMvc.perform(get("/api/hello").header(HEADER, UNKNOWN).header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isUnauthorized());
    }

    // ---- Where the key is NOT accepted ---------------------------------------------------------------

    @Test
    void theWebChainIgnoresTheKey() throws Exception {
        // The web chain has no API key filter: the header is not even read.
        mockMvc.perform(get("/account").header(HEADER, REPORTS))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void theJsonLoginEndpointIsForPasswordsOnly() throws Exception {
        // A key is not a user name: the endpoint builds a UsernamePasswordAuthenticationToken.
        mockMvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("{\"username\":\"partner-reports\",\"password\":\"" + REPORTS + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aValidKeyCreatesNoSession() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HEADER, REPORTS))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"));
    }
}
