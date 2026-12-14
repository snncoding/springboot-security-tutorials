package com.snncoding.security.refresh.fundamentals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * 04.01 Refresh Fundamentals: two tokens with two jobs. The access token opens the API for 15 minutes; the
 * refresh token gets a new access token without the password.
 */
class RefreshFundamentalsTests extends ApiTestSupport {

    @Test
    void aLoginReturnsAnAccessTokenAndARefreshToken() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"alice-password\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.expires_in").value(900))
                .andExpect(jsonPath("$.refresh_token").isString())
                .andExpect(jsonPath("$.refresh_token_expires_in").value(7 * 24 * 3600));
    }

    @Test
    void theRefreshTokenIsOpaqueNotAJwt() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        assertThat(tokens.access().split("\\.")).hasSize(3);
        assertThat(tokens.refresh()).hasSize(43).doesNotContain(".").matches("[A-Za-z0-9_-]+");
    }

    @Test
    void aRefreshReturnsANewPairThatWorks() throws Exception {
        Tokens first = loginPair("alice", "alice-password");

        Tokens second = refreshPair(first.refresh());

        assertThat(second.access()).isNotEqualTo(first.access());
        assertThat(second.refresh()).isNotEqualTo(first.refresh());
        mockMvc.perform(get("/api/me").with(bearer(second.access())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void afterTheAccessTokenExpiredTheRefreshTokenStillWorks() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        clock.advance(Duration.ofMinutes(16));

        mockMvc.perform(get("/api/me").with(bearer(tokens.access())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token expired"));

        Tokens fresh = refreshPair(tokens.refresh());
        mockMvc.perform(get("/api/me").with(bearer(fresh.access())))
                .andExpect(status().isOk());
    }

    @Test
    void theRefreshNeedsNoAuthorizationHeaderAndNoPassword() throws Exception {
        Tokens tokens = loginPair("bob", "bob-password");

        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.refresh())))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void theRefreshTokenDoesNotOpenTheApi() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        mockMvc.perform(get("/api/me").with(bearer(tokens.refresh())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token is invalid"));
    }

    @Test
    void theAccessTokenIsNotARefreshToken() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.access())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));
    }

    @Test
    void aRefreshWithoutATokenIsABadRequest() throws Exception {
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theRefreshTokenWorksForSevenDays() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        clock.advance(Duration.ofDays(7).minusMinutes(1));

        assertThat(refresh(tokens.refresh()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void afterSevenDaysTheUserMustLogInAgain() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        clock.advance(Duration.ofDays(7).plusSeconds(1));

        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.refresh())))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.error").value("invalid_grant"))
                .andExpect(jsonPath("$.detail").value(
                        "The refresh token is invalid, expired or revoked. Log in again."));
    }

    @Test
    void theNewAccessTokenKeepsTheRolesOfTheUser() throws Exception {
        Tokens tokens = refreshPair(loginPair("bob", "bob-password").refresh());

        assertThat(claimOf(tokens.access(), "roles")).asString().contains("ADMIN", "USER");
        mockMvc.perform(get("/api/admin/users").with(bearer(tokens.access())))
                .andExpect(status().isOk());
    }
}
