package com.snncoding.security.refresh.module03.csrfcors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * 03.10 CSRF and CORS for Stateless APIs.
 */
class CsrfAndCorsTests extends ApiTestSupport {

    private static final String SPA = "http://localhost:5173";
    private static final String EVIL = "https://evil.example";

    @Test
    void aPostWithATokenNeedsNoCsrfToken() throws Exception {
        mockMvc.perform(post("/api/orders").with(bearer(tokenFor("alice", "alice-password")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"978-1-61729-875-6\",\"quantity\":2}"))
                .andExpect(status().isCreated());
    }

    @Test
    void aPostWithoutATokenIsRefusedBecauseNoCookieCanLogItIn() throws Exception {
        // What a forged form on another site could send: no Authorization header. Nothing authenticates it.
        mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("isbn=978-1-61729-875-6&quantity=2"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theApiSetsNoCookieAMaliciousPageCouldRideOn() throws Exception {
        var response = login("alice", "alice-password").getResponse();
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
    }

    @Test
    void aPreflightFromTheSpaIsAllowed() throws Exception {
        mockMvc.perform(options("/api/orders")
                        .header(HttpHeaders.ORIGIN, SPA)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization, content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, SPA))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "GET,POST,PUT,DELETE"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "authorization, content-type"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    void thePreflightNeedsNoToken() throws Exception {
        // The browser never sends the Authorization header with a preflight. A 401 here would block the SPA.
        mockMvc.perform(options("/api/admin/users")
                        .header(HttpHeaders.ORIGIN, SPA)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
                .andExpect(status().isOk());
    }

    @Test
    void aPreflightFromAnotherOriginIsRefused() throws Exception {
        mockMvc.perform(options("/api/orders")
                        .header(HttpHeaders.ORIGIN, EVIL)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void theRealRequestOfTheSpaGetsTheCorsHeaders() throws Exception {
        mockMvc.perform(get("/api/me").header(HttpHeaders.ORIGIN, SPA)
                        .with(bearer(tokenFor("alice", "alice-password"))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, SPA));
    }

    @Test
    void theSpaMayReadWhyA401Happened() throws Exception {
        mockMvc.perform(get("/api/me").header(HttpHeaders.ORIGIN, SPA))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, SPA))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "WWW-Authenticate"));
    }

    @Test
    void aSimpleRequestFromAnotherOriginIsRefusedToo() throws Exception {
        mockMvc.perform(get("/api/public/books").header(HttpHeaders.ORIGIN, EVIL))
                .andExpect(status().isForbidden());
    }
}
