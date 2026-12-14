package com.snncoding.security.refresh.module03.complete;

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
 * 03.11 Complete App: erin's morning with the bookshop app, from the login to the expired token.
 */
class UserJourneyTests extends ApiTestSupport {

    @Test
    void erinLogsInOrdersAndIsAskedToLogInAgainAfterFifteenMinutes() throws Exception {
        // 1. The catalogue is public.
        mockMvc.perform(get("/api/public/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Effective Java"));

        // 2. Ordering needs a login.
        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"978-1-09-810432-3\",\"quantity\":1}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer realm=\"bookshop\""));

        // 3. erin logs in once ...
        String token = tokenFor("erin", "bücher:2026");

        // 4. ... and uses the token for every request.
        mockMvc.perform(post("/api/orders").with(bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"978-1-09-810432-3\",\"quantity\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customer").value("erin"));
        mockMvc.perform(get("/api/orders").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isbn").value("978-1-09-810432-3"));

        // 5. She is a customer, not an administrator.
        mockMvc.perform(get("/api/admin/users").with(bearer(token)))
                .andExpect(status().isForbidden());

        // 6. Twenty minutes later the token has expired; the app shows the login again.
        clock.advance(Duration.ofMinutes(20));
        mockMvc.perform(get("/api/orders").with(bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token expired"));

        // 7. A new login, a new token, and her order is still there.
        String fresh = tokenFor("erin", "bücher:2026");
        mockMvc.perform(get("/api/orders").with(bearer(fresh)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customer").value("erin"));
    }

    @Test
    void bobSeesTheUsersButNeverTheirPasswordHashes() throws Exception {
        String token = tokenFor("bob", "bob-password");

        mockMvc.perform(get("/api/admin/users").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("alice"))
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andExpect(jsonPath("$[?(@.username == 'frank')].locked").value(true));
    }
}
