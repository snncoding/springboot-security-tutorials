package com.snncoding.security.refresh.module03.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.TestTokens;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 03.09 Error Handling: three kinds of refusal, three answers, one shape.
 */
class ErrorHandlingTests extends ApiTestSupport {

    @Test
    void noTokenIs401WithTheBareChallenge() throws Exception {
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"bookshop\""))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value(
                        "Authentication is required. Send an access token: Authorization: Bearer <token>"))
                .andExpect(jsonPath("$.instance").value("/api/orders"));
    }

    @Test
    void aBadTokenIs401WithInvalidToken() throws Exception {
        mockMvc.perform(get("/api/orders").with(bearer("x.y.z")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.containsString(
                        "error=\"invalid_token\"")));
    }

    @Test
    void anExpiredTokenSaysSoAndNothingMore() throws Exception {
        String token = tokenFor("alice", "alice-password");
        clock.advance(Duration.ofMinutes(20));

        MvcResult result = mockMvc.perform(get("/api/orders").with(bearer(token))).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString())
                .contains("The access token expired")
                // The detail of the decoder ("Jwt expired at 2026-...") stays in the log.
                .doesNotContain("Jwt expired at");
    }

    @Test
    void theRefusalNeverEchoesTheTokenOrTheInternalReason() throws Exception {
        String forged = TestTokens.hs256(TestTokens.OTHER_SECRET,
                TestTokens.claims("alice", List.of("USER"), clock.instant(), b -> b));

        MvcResult result = mockMvc.perform(get("/api/orders").with(bearer(forged))).andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain(forged)
                .doesNotContain("signature")
                .doesNotContain("Exception");
    }

    @Test
    void aValidTokenWithoutTheRoleIs403() throws Exception {
        mockMvc.perform(get("/api/admin/users").with(bearer(tokenFor("alice", "alice-password"))))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("You are authenticated, but you may not access this resource."));
    }

    @Test
    void aWrongLoginIs401WithTheSameShape() throws Exception {
        MvcResult result = login("alice", "nope");

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString())
                .contains("\"title\":\"Unauthorized\"")
                .contains("\"instance\":\"/api/auth/login\"");
    }
}
