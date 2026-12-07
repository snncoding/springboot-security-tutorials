package com.snncoding.security.authenticationprovider.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static com.snncoding.security.authenticationprovider.BasicAuth.basic;
import static com.snncoding.security.authenticationprovider.BasicAuth.bob;
import static com.snncoding.security.authenticationprovider.BasicAuth.erin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The HTTP Basic protocol itself: the challenge, the realm, how the header is parsed, and that
 * nothing is remembered between requests.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HttpBasicHeaderTests {

    private static final String CHALLENGE = "Basic realm=\"Bookshop API\", charset=\"UTF-8\"";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void anonymousCallerGetsTheChallengeWithOurRealm() throws Exception {
        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE));
    }

    @Test
    void wrongCredentialsGetTheSameChallenge() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("bob", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE));
    }

    @Test
    void javaScriptCallersGet401WithoutAChallenge() throws Exception {
        // X-Requested-With: XMLHttpRequest marks a script call. No WWW-Authenticate, so the browser
        // shows no login dialog and the script can handle the 401 itself.
        mockMvc.perform(get("/api/hello").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    void theHeaderIsOnlyBase64() {
        String header = bob();

        String decoded = new String(Base64.getDecoder().decode(header.substring("Basic ".length())),
                StandardCharsets.UTF_8);
        // Anybody who sees the header sees the password: Base64 is an encoding, not encryption.
        assertThat(decoded).isEqualTo("bob:bob-password");
    }

    @Test
    void theSchemeNameIsCaseInsensitive() throws Exception {
        String lowerCase = "basic " + bob().substring("Basic ".length());

        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, lowerCase))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("bob"));
    }

    @Test
    void theCredentialsAreSplitAtTheFirstColon() throws Exception {
        // erin's password is "bücher:2026": everything after the first colon is the password.
        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, erin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("erin"));
    }

    @Test
    void theCredentialsAreDecodedAsUtf8() throws Exception {
        // The same password, but encoded as ISO-8859-1: the server reads other bytes for 'ü'.
        mockMvc.perform(get("/api/public/whoami")
                        .header(HttpHeaders.AUTHORIZATION, basic("erin", "bücher:2026", StandardCharsets.ISO_8859_1)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidBase64Is401() throws Exception {
        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, "Basic !!!"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE));
    }

    @Test
    void credentialsWithoutAColonAre401() throws Exception {
        String noColon = "Basic " + Base64.getEncoder().encodeToString("bobbob-password".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, noColon))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void otherSchemesAreIgnoredByHttpBasic() throws Exception {
        // BasicAuthenticationFilter only reacts to "Basic". A Bearer token is simply not looked at.
        mockMvc.perform(get("/api/public/whoami").header(HttpHeaders.AUTHORIZATION, "Bearer abc.def.ghi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("anonymousUser"));
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aSuccessfulLoginCreatesNoSession() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void aRejectedRequestCreatesNoSessionEither() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/hello"))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void withoutTheHeaderTheNextRequestIsAnonymousAgain() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk());

        // Nothing was remembered: no session, no cookie. Each request must carry its credentials.
        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isUnauthorized());
    }
}
