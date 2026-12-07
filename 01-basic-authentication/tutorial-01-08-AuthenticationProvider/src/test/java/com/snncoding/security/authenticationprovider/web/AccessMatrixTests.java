package com.snncoding.security.authenticationprovider.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static com.snncoding.security.authenticationprovider.BasicAuth.alice;
import static com.snncoding.security.authenticationprovider.BasicAuth.basic;
import static com.snncoding.security.authenticationprovider.BasicAuth.bob;
import static com.snncoding.security.authenticationprovider.BasicAuth.carol;
import static com.snncoding.security.authenticationprovider.BasicAuth.frank;
import static com.snncoding.security.authenticationprovider.BasicAuth.partner;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The access matrix of this tutorial: every endpoint, called by every kind of caller.
 * <p>
 * Every user against every access level, through the real filters. The rules are those of 01.02;
 * the only login mechanism is HTTP Basic. HttpBasicHeaderTests looks at the header itself.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AccessMatrixTests {

    @Autowired
    private MockMvc mockMvc;

    // ---------- /api/public/whoami: permitAll() ----------

    @Test
    void anonymousCallerIsAnonymousUser() throws Exception {
        mockMvc.perform(get("/api/public/whoami"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("anonymousUser"))
                .andExpect(jsonPath("$.authenticated").value(false));
    }

    @Test
    void bobIsAuthenticatedWithBothRolesAndThePasswordFactor() throws Exception {
        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("bob"))
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.authorities",
                        containsInAnyOrder("FACTOR_PASSWORD", "ROLE_ADMIN", "ROLE_USER")));
    }

    @Test
    void userNameIsCaseInsensitiveButThePrincipalKeepsTheStoredName() throws Exception {
        mockMvc.perform(get("/api/public/whoami")
                        .header(HttpHeaders.AUTHORIZATION, basic("ALICE", "alice-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("alice"));
    }

    @Test
    void passwordIsCaseSensitive() throws Exception {
        mockMvc.perform(get("/api/public/whoami")
                        .header(HttpHeaders.AUTHORIZATION, basic("alice", "ALICE-PASSWORD")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- carol: the account exists but is disabled ----------

    @Test
    void disabledCarolGets401EvenWithTheCorrectPassword() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, carol()))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")));
    }

    @Test
    void disabledCarolGets401EvenOnThePublicEndpoint() throws Exception {
        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, carol()))
                .andExpect(status().isUnauthorized());
    }

    // ---------- frank: the account exists but is locked (new in 01.07) ----------

    @Test
    void lockedFrankGets401EvenWithTheCorrectPassword() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, frank()))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")));
    }

    // ---------- /api/user/**: hasRole('USER') ----------

    @Test
    void aliceOnUserEndpointGets200() throws Exception {
        mockMvc.perform(get("/api/user/profile").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isOk());
    }

    @Test
    void bobOnUserEndpointGets200() throws Exception {
        mockMvc.perform(get("/api/user/profile").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk());
    }

    // ---------- /api/admin/report: hasRole('ADMIN') ----------

    @Test
    void anonymousCallerOnAdminEndpointGets401() throws Exception {
        mockMvc.perform(get("/api/admin/report"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aliceOnAdminEndpointGets403() throws Exception {
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isForbidden());
    }

    @Test
    void bobOnAdminEndpointGets200() throws Exception {
        // The cell that was empty in tutorial 01.02: finally somebody holds ROLE_ADMIN.
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Admin report: 42 new orders today."));
    }

    @Test
    void bobWithWrongPasswordGets401() throws Exception {
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, basic("bob", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- /api/admin/users/{username}: hasRole('ADMIN') ----------

    @Test
    void bobCanReadTheUserStoreWithoutSeeingPasswords() throws Exception {
        mockMvc.perform(get("/api/admin/users/carol").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("carol"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_USER"))
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.accountNonLocked").value(true))
                .andExpect(jsonPath("$.passwordFormat").value("bcrypt"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void theHashIsNeverPartOfTheResponse() throws Exception {
        String body = mockMvc.perform(get("/api/admin/users/alice").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(body).doesNotContain("$2a$");
    }

    @Test
    void bobGets404ForAnUnknownUser() throws Exception {
        mockMvc.perform(get("/api/admin/users/mallory").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isNotFound());
    }

    @Test
    void aliceMayNotReadTheUserStore() throws Exception {
        mockMvc.perform(get("/api/admin/users/bob").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isForbidden());
    }

    // ---- Since 01.06: the partner's technical account -------------------------------------

    @Test
    void partnerReadsThePartnerReport() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HttpHeaders.AUTHORIZATION, partner()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("Partner report")));
    }

    @Test
    void partnerMayNotReadUserPages() throws Exception {
        mockMvc.perform(get("/api/user/profile").header(HttpHeaders.AUTHORIZATION, partner()))
                .andExpect(status().isForbidden());
    }

    @Test
    void bobIsNoPartner() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousCallerOnPartnerEndpointGets401() throws Exception {
        mockMvc.perform(get("/api/partner/report"))
                .andExpect(status().isUnauthorized());
    }
}
