package com.snncoding.security.completeapp.errors;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.completeapp.ApiKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * New in 01.09: every 401 of the API chain is written by ProblemDetailsAuthenticationEntryPoint, whichever
 * filter detected the problem. The web chain keeps its own entry point: a redirect to the login page.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthenticationEntryPointTests {

    private static final String CHALLENGE = "Basic realm=\"Bookshop API\", charset=\"UTF-8\"";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anonymousCallerGetsProblemJsonAndTheChallenge() throws Exception {
        // Detected by the ExceptionTranslationFilter: InsufficientAuthenticationException.
        expectProblem401(mockMvc.perform(get("/api/hello")), "/api/hello")
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAuthenticationEntryPoint.MISSING));
    }

    @Test
    void wrongPasswordGetsTheSameShape() throws Exception {
        // Detected by the BasicAuthenticationFilter: BadCredentialsException.
        expectProblem401(mockMvc.perform(get("/api/hello").with(httpBasic("alice", "wrong"))), "/api/hello")
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAuthenticationEntryPoint.REFUSED));
    }

    @Test
    void lockedAccountLooksExactlyLikeAWrongPassword() throws Exception {
        // LockedException in the log, the same "refused" for the caller.
        expectProblem401(mockMvc.perform(get("/api/hello").with(httpBasic("frank", "frank-password"))),
                "/api/hello")
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAuthenticationEntryPoint.REFUSED));
    }

    @Test
    void wrongApiKeyGetsTheSameShape() throws Exception {
        // Detected by the API key AuthenticationFilter; its failure handler calls the entry point.
        expectProblem401(mockMvc.perform(get("/api/partner/report").header(ApiKeys.HEADER, ApiKeys.UNKNOWN)),
                "/api/partner/report")
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAuthenticationEntryPoint.REFUSED));
    }

    @Test
    void revokedApiKeyGetsTheSameShape() throws Exception {
        expectProblem401(mockMvc.perform(get("/api/partner/report").header(ApiKeys.HEADER, ApiKeys.REVOKED)),
                "/api/partner/report");
    }

    @Test
    void browserScriptsGetNoChallenge() throws Exception {
        mockMvc.perform(get("/api/hello").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE)));
    }

    @Test
    void theWebChainStillRedirectsToTheLoginPage() throws Exception {
        // Another chain, another entry point: LoginUrlAuthenticationEntryPoint of formLogin().
        mockMvc.perform(get("/account"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }

    private ResultActions expectProblem401(ResultActions actions, String path) throws Exception {
        return actions
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE)))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value(path));
    }
}
