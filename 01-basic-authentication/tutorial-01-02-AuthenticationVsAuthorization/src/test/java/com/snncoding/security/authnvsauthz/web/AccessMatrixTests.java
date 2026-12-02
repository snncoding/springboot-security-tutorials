package com.snncoding.security.authnvsauthz.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static com.snncoding.security.authnvsauthz.BasicAuth.alice;
import static com.snncoding.security.authnvsauthz.BasicAuth.basic;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The access matrix of this tutorial: every endpoint, called as anonymous, as alice and with wrong credentials.
 * <p>
 * Read the test names as sentences. 401 always means "authentication failed or is missing",
 * 403 always means "authenticated, but not allowed".
 */
@SpringBootTest
@AutoConfigureMockMvc
class AccessMatrixTests {

    @Autowired
    private MockMvc mockMvc;

    // ---------- /api/public/whoami: permitAll() ----------

    @Test
    void anonymousCallerMayCallPublicEndpointAndIsAnonymousUser() throws Exception {
        mockMvc.perform(get("/api/public/whoami"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("anonymousUser"))
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_ANONYMOUS"))
                .andExpect(jsonPath("$.type").value("AnonymousAuthenticationToken"));
    }

    @Test
    void aliceOnPublicEndpointIsAuthenticatedWithRoleUser() throws Exception {
        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("alice"))
                .andExpect(jsonPath("$.authenticated").value(true))
                // ROLE_USER comes from the user store. FACTOR_PASSWORD is added by Spring Security 7 during
                // authentication: it records HOW alice proved her identity (here: with a password).
                .andExpect(jsonPath("$.authorities", containsInAnyOrder("FACTOR_PASSWORD", "ROLE_USER")))
                .andExpect(jsonPath("$.type").value("UsernamePasswordAuthenticationToken"));
    }

    @Test
    void wrongPasswordFailsEvenOnPublicEndpointBecauseAuthenticationRunsFirst() throws Exception {
        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, basic("alice", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- /api/hello: authenticated() ----------

    @Test
    void anonymousCallerOnAuthenticatedEndpointGets401() throws Exception {
        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")));
    }

    @Test
    void aliceOnAuthenticatedEndpointGets200() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Hello, you are authenticated!"));
    }

    @Test
    void unknownUserGets401LikeAWrongPassword() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("mallory", "alice-password")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- /api/user/**: hasRole('USER') ----------

    @Test
    void anonymousCallerOnUserEndpointGets401() throws Exception {
        mockMvc.perform(get("/api/user/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aliceWithRoleUserOnUserEndpointGets200() throws Exception {
        mockMvc.perform(get("/api/user/profile").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Your profile: you have the role USER."));
    }

    // ---------- /api/admin/**: hasRole('ADMIN') ----------

    @Test
    void anonymousCallerOnAdminEndpointGets401Not403() throws Exception {
        // Not 403: an anonymous caller is first asked to authenticate.
        mockMvc.perform(get("/api/admin/report"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")));
    }

    @Test
    void aliceWithoutRoleAdminOnAdminEndpointGets403() throws Exception {
        // Alice is authenticated (we know who she is) but not authorized (she lacks ROLE_ADMIN).
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    void wrongPasswordOnAdminEndpointGets401BecauseAuthenticationFailsFirst() throws Exception {
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, basic("alice", "wrong")))
                .andExpect(status().isUnauthorized());
    }
}
