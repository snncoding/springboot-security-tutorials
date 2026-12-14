package com.snncoding.security.refresh.complete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.snncoding.security.refresh.ApiTestSupport;
import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;

/**
 * 04.07 Complete App: the Behaviour Matrix of Chapter 6, one row per lifecycle state. Each row starts from a
 * fresh login of alice, brings the session into the state, then tries the access token and the refresh token.
 */
class LifecycleMatrixTests extends ApiTestSupport {

    @ParameterizedTest(name = "{0}: access -> {1}, refresh -> {2}")
    @CsvSource({
            // state,                       access token, refresh token
            "just logged in,                200,          200",
            "access token expired,          401,          200",
            "refresh token expired,         401,          400",
            "session older than 30 days,    401,          400",
            "refresh token reused,          401,          400",
            "logged out,                    401,          400",
            "logged out everywhere,         401,          400",
            "session revoked by the user,   401,          400",
            "sessions revoked by an admin,  401,          400",
    })
    void lifecycle(String state, int accessStatus, int refreshStatus) throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        String refreshToken = tokens.refresh();
        String access = tokens.access();

        switch (state) {
            case "just logged in" -> { }
            case "access token expired" -> clock.advance(Duration.ofMinutes(16));
            case "refresh token expired" -> clock.advance(Duration.ofDays(8));
            case "session older than 30 days" -> {
                for (int i = 0; i < 4; i++) {           // refreshed every 6 days, until day 24
                    clock.advance(Duration.ofDays(6));
                    refreshToken = refreshPair(refreshToken).refresh();
                }
                clock.advance(Duration.ofDays(6).plusSeconds(1)); // day 30: the session is over
            }
            case "refresh token reused" -> {
                Tokens next = refreshPair(refreshToken);
                refresh(refreshToken);                   // the reuse
                access = next.access();
                refreshToken = next.refresh();
            }
            case "logged out" -> mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                    .content(refreshBody(refreshToken)));
            case "logged out everywhere" -> mockMvc.perform(post("/api/auth/logout-all").with(bearer(access)));
            case "session revoked by the user" -> {
                String other = loginPair("alice", "alice-password").access();
                mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/me/sessions/" + claimOf(access, "sid")).with(bearer(other)));
            }
            case "sessions revoked by an admin" -> mockMvc.perform(post("/api/admin/users/alice/revoke-sessions")
                    .with(bearer(tokenFor("bob", "bob-password"))));
            default -> throw new IllegalArgumentException(state);
        }

        assertThat(mockMvc.perform(get("/api/me").with(bearer(access))).andReturn().getResponse().getStatus())
                .as("access token").isEqualTo(accessStatus);
        assertThat(refresh(refreshToken).getResponse().getStatus())
                .as("refresh token").isEqualTo(refreshStatus);
    }
}
