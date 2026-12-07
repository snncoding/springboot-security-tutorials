package com.snncoding.security.authenticationprovider.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static com.snncoding.security.authenticationprovider.BasicAuth.basic;
import static com.snncoding.security.authenticationprovider.BasicAuth.bob;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The behaviour matrix of POST /api/auth/login: our own code calling the AuthenticationManager.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class LoginEndpointTests {

    private static final String SAME_DETAIL = "Invalid username or password.";

    @Autowired
    private MockMvc mockMvc;

    // ---- Accepted ------------------------------------------------------------------------

    @Test
    void aliceIsAccepted() throws Exception {
        login("alice", "alice-password")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.authorities", containsInAnyOrder("FACTOR_PASSWORD", "ROLE_USER")))
                .andExpect(jsonPath("$.type").value("UsernamePasswordAuthenticationToken"))
                .andExpect(jsonPath("$.credentialsErased").value(true));
    }

    @Test
    void theStoredNameIsReturnedNotTheTypedOne() throws Exception {
        login("ALICE", "alice-password")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void erinsPasswordWithAColonWorksInJson() throws Exception {
        // In a JSON body the colon is just a character: there is no "user:password" string to split.
        login("erin", "bücher:2026")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("erin"));
    }

    // ---- Refused: every reason looks the same from outside --------------------------------

    @ParameterizedTest(name = "{0} / {1} -> 401, reason {2}")
    @CsvSource({
            "alice,   wrong,          BadCredentialsException",
            "mallory, secret,         BadCredentialsException",
            "carol,   carol-password, DisabledException",
            "carol,   wrong,          DisabledException",
            "frank,   frank-password, LockedException",
            "frank,   wrong,          LockedException"})
    void everyFailureGivesTheSame401(String username, String password, String reason, CapturedOutput output)
            throws Exception {
        login(username, password)
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(SAME_DETAIL))
                // A JSON client must not trigger the browser's login dialog.
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));

        // The real reason is only in the log, written by the SecurityEventLogger.
        assertThat(output).contains("AUTHENTICATION failure: user=" + username + " reason=" + reason);
    }

    @Test
    void anEmptyJsonObjectIsRefusedLikeAWrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(SAME_DETAIL));
    }

    @Test
    void aMissingBodyIsABadRequest() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    // ---- What the endpoint does NOT do ----------------------------------------------------

    @Test
    void aSuccessfulLoginCreatesNoSessionAndNoCookie() throws Exception {
        MvcResult result = login("alice", "alice-password").andExpect(status().isOk()).andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void theNextRequestIsStillAnonymous() throws Exception {
        login("alice", "alice-password").andExpect(status().isOk());

        mockMvc.perform(get("/api/public/whoami"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("anonymousUser"));
    }

    @Test
    void onlyPostIsOpen() throws Exception {
        // GET /api/auth/login matches no permitAll rule: it falls to anyRequest().authenticated().
        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theLoginEndpointNeedsNoCsrfTokenButOtherPostsDo() throws Exception {
        login("alice", "alice-password").andExpect(status().isOk());

        // Any other POST in the API chain is still checked for a CSRF token.
        mockMvc.perform(post("/api/hello").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isForbidden());
    }

    @Test
    void aWrongBasicHeaderFailsBeforeTheControllerRuns() throws Exception {
        // The BasicAuthenticationFilter runs first and uses the same manager: the body is never read.
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, basic("alice", "wrong"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("alice", "alice-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(HttpHeaders.WWW_AUTHENTICATE));
    }

    private ResultActions login(String username, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(username, password)));
    }

    private static String json(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }
}
