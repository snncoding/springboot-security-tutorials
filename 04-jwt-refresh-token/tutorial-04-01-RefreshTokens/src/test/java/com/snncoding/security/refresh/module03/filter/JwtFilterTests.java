package com.snncoding.security.refresh.module03.filter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

/**
 * 03.06 JWT Filter: what the filter does with each kind of Authorization header.
 */
class JwtFilterTests extends ApiTestSupport {

    @Test
    void noHeaderMeansAnonymousAndAProtectedEndpointAsksForAToken() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"bookshop\""));
    }

    @Test
    void noHeaderOnAPublicEndpointIsFine() throws Exception {
        mockMvc.perform(get("/api/public/books"))
                .andExpect(status().isOk());
    }

    @Test
    void aValidTokenAuthenticatesTheRequest() throws Exception {
        String token = tokenFor("alice", "alice-password");

        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void theSchemeIsCaseInsensitive() throws Exception {
        String token = tokenFor("alice", "alice-password");

        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void anotherSchemeIsIgnoredNotAuthenticated() throws Exception {
        // HTTP Basic is switched off in module 03: the filter ignores the header, the request stays anonymous.
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Basic YWxpY2U6YWxpY2UtcGFzc3dvcmQ="))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"bookshop\""));
    }

    @Test
    void bearerWithoutATokenIsAnInvalidToken() throws Exception {
        mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, "Bearer "))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token is invalid"));
    }

    @Test
    void aBrokenTokenIsRefusedEvenOnAPublicEndpoint() throws Exception {
        // The client believes it is logged in. It must learn that its token is broken.
        mockMvc.perform(get("/api/public/books").with(bearer("broken.token.value")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token is invalid"));
    }

    @Test
    void aTokenInTheQueryStringIsNotRead() throws Exception {
        // RFC 6750 allows ?access_token=..., but URLs end up in logs and browser history. We do not read it.
        String token = tokenFor("alice", "alice-password");

        mockMvc.perform(get("/api/me").param("access_token", token))
                .andExpect(status().isUnauthorized());
    }
}
