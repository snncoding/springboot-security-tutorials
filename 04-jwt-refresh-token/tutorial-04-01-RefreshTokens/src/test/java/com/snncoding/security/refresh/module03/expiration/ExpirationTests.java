package com.snncoding.security.refresh.module03.expiration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * 03.08 Expiration: 15 minutes of validity, 30 seconds of clock skew, then "expired".
 */
class ExpirationTests extends ApiTestSupport {

    private static final String EXPIRED = "Bearer realm=\"bookshop\", error=\"invalid_token\", "
            + "error_description=\"The access token expired\"";

    @Test
    void theTokenWorksForFifteenMinutes() throws Exception {
        String token = tokenFor("alice", "alice-password");

        clock.advance(Duration.ofMinutes(14).plusSeconds(59));

        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void theClockSkewGivesThirtySecondsMore() throws Exception {
        String token = tokenFor("alice", "alice-password");

        clock.advance(Duration.ofMinutes(15).plusSeconds(29));

        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void afterThatTheTokenIsExpired() throws Exception {
        String token = tokenFor("alice", "alice-password");

        clock.advance(Duration.ofMinutes(15).plusSeconds(31));

        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", EXPIRED))
                .andExpect(jsonPath("$.detail").value("The access token expired"));
    }

    @Test
    void anExpiredTokenIsRefusedOnPublicEndpointsToo() throws Exception {
        String token = tokenFor("alice", "alice-password");
        clock.advance(Duration.ofHours(1));

        mockMvc.perform(get("/api/public/books").with(bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", EXPIRED));
    }

    @Test
    void aNewLoginGivesANewWorkingToken() throws Exception {
        tokenFor("alice", "alice-password");
        clock.advance(Duration.ofHours(1));

        String fresh = tokenFor("alice", "alice-password");

        mockMvc.perform(get("/api/me").with(bearer(fresh)))
                .andExpect(status().isOk());
    }

    @Test
    void anExpiredTokenOfAnAdministratorIsJustAsExpired() throws Exception {
        String token = tokenFor("bob", "bob-password");
        clock.advance(Duration.ofMinutes(16));

        mockMvc.perform(get("/api/admin/users").with(bearer(token)))
                .andExpect(status().isUnauthorized());
    }
}
