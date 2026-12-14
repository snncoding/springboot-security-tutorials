package com.snncoding.security.refresh.module03.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 03.05 Authentication API: POST /api/auth/login.
 */
class LoginApiTests extends ApiTestSupport {

    @Test
    void aCorrectPasswordGivesABearerTokenFor15Minutes() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"alice-password\"}"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.access_token").isString())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.expires_in").value(900))
                .andExpect(jsonPath("$.expires_at").isString())
                // A token is a credential: no browser or proxy may cache it (RFC 6749 5.1).
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void aPasswordWithSpecialCharactersWorks() throws Exception {
        assertThat(login("erin", "bücher:2026").getResponse().getStatus()).isEqualTo(200);
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource({
            "alice, wrong-password, wrong password",
            "ghost, ghost-password, unknown user",
            "carol, carol-password, disabled account",
            "frank, frank-password, locked account",
            "gina,  gina-password,  email not verified"})
    void everyFailedLoginGetsTheSameAnswer(String username, String password, String why) throws Exception {
        MvcResult result = login(username, password);

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentType()).isEqualTo("application/problem+json");
        assertThat(result.getResponse().getContentAsString())
                .contains("\"detail\":\"Invalid username or password.\"")
                .doesNotContain("access_token")
                .doesNotContainIgnoringCase("locked")
                .doesNotContainIgnoringCase("disabled");
    }

    @Test
    void aMissingFieldIsABadRequest() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void theLoginCreatesNoSessionAndNoCookie() throws Exception {
        MvcResult result = login("alice", "alice-password");

        assertThat(result.getRequest().getSession(false)).isNull();
        assertThat(result.getResponse().getCookies()).isEmpty();
        assertThat(result.getResponse().getHeader("Set-Cookie")).isNull();
    }

    @Test
    void theLoginEndpointOnlyAcceptsPost() throws Exception {
        // GET is not permitted for anonymous callers: only POST /api/auth/login is open.
        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theTokenOfTheLoginOpensTheApi() throws Exception {
        String token = tokenFor("alice", "alice-password");

        mockMvc.perform(get("/api/orders").with(bearer(token)))
                .andExpect(status().isOk());
    }
}
