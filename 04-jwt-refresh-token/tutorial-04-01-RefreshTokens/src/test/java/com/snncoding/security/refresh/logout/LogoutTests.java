package com.snncoding.security.refresh.logout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.session.OpaqueTokens;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 04.05 Logout: with stateless access tokens, "log out" means: end the session on the server, and make the
 * access token useless before it expires.
 */
class LogoutTests extends ApiTestSupport {

    private ResultActions logout(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refreshToken)));
    }

    @Test
    void logoutEndsTheSessionAndTheAccessToken() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        logout(tokens.refresh()).andExpect(status().isNoContent());

        assertThat(refresh(tokens.refresh()).getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(get("/api/me").with(bearer(tokens.access()))).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutWorksWithAnExpiredAccessToken() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        clock.advance(Duration.ofHours(2));

        // No Authorization header at all: the refresh token is enough to end the session.
        logout(tokens.refresh()).andExpect(status().isNoContent());

        assertThat(refresh(tokens.refresh()).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void loggingOutTwiceIsFine() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        logout(tokens.refresh()).andExpect(status().isNoContent());
        logout(tokens.refresh()).andExpect(status().isNoContent());
    }

    @Test
    void anUnknownTokenStillGets204() throws Exception {
        logout(OpaqueTokens.generate()).andExpect(status().isNoContent());
    }

    @Test
    void logoutWithoutARefreshTokenIsABadRequest() throws Exception {
        mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void logoutOnOneDeviceKeepsTheOtherDevicesLoggedIn() throws Exception {
        Tokens phone = loginPair("alice", "alice-password");
        Tokens laptop = loginPair("alice", "alice-password");

        logout(phone.refresh()).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/me").with(bearer(laptop.access()))).andExpect(status().isOk());
        assertThat(refresh(laptop.refresh()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void aSignedInUserCannotLogOutSomebodyElse() throws Exception {
        Tokens alice = loginPair("alice", "alice-password");
        Tokens erin = loginPair("erin", "bücher:2026");

        // erin sends alice's refresh token together with erin's own access token: not erin's session.
        mockMvc.perform(post("/api/auth/logout").with(bearer(erin.access()))
                        .contentType(MediaType.APPLICATION_JSON).content(refreshBody(alice.refresh())))
                .andExpect(status().isNoContent());

        assertThat(refresh(alice.refresh()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void logoutEverywhereEndsEverySession() throws Exception {
        Tokens phone = loginPair("dave", "dave-password");
        Tokens laptop = loginPair("dave", "dave-password");

        mockMvc.perform(post("/api/auth/logout-all").with(bearer(laptop.access())))
                .andExpect(status().isNoContent());

        assertThat(refresh(phone.refresh()).getResponse().getStatus()).isEqualTo(400);
        assertThat(refresh(laptop.refresh()).getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(get("/api/me").with(bearer(phone.access()))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/me").with(bearer(laptop.access()))).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEverywhereNeedsAnAccessToken() throws Exception {
        mockMvc.perform(post("/api/auth/logout-all")).andExpect(status().isUnauthorized());
    }
}
