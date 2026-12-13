package com.snncoding.security.completeapp.errors;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.completeapp.ApiKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * New in 01.09: every 403 of the API chain is written by ProblemDetailsAccessDeniedHandler; the web chain
 * forwards to its access-denied page.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AccessDeniedHandlerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aUserWithoutTheRoleGetsProblemJson() throws Exception {
        mockMvc.perform(get("/api/admin/report").with(httpBasic("alice", "alice-password")))
                .andExpect(status().isForbidden())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE)))
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAccessDeniedHandler.FORBIDDEN))
                .andExpect(jsonPath("$.instance").value("/api/admin/report"));
    }

    @Test
    void anApiKeyWithoutTheRoleGetsTheSameAnswer() throws Exception {
        mockMvc.perform(get("/api/user/profile").header(ApiKeys.HEADER, ApiKeys.REPORTS))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAccessDeniedHandler.FORBIDDEN));
    }

    @Test
    void theAnswerDoesNotNameTheMissingRole() throws Exception {
        String body = mockMvc.perform(get("/api/admin/report").with(httpBasic("alice", "alice-password")))
                .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(body).doesNotContain("ADMIN");
    }

    @Test
    void anAnonymousCallerIsSentToTheEntryPointNotTheHandler() throws Exception {
        // Not logged in: "log in first" (401), not "you may not" (403).
        mockMvc.perform(get("/api/admin/report")).andExpect(status().isUnauthorized());
    }

    @Test
    void aPostWithoutCsrfTokenOnTheApiGetsTheCsrfDetail() throws Exception {
        // The CsrfFilter runs before any login filter and hands its AccessDeniedException (a CsrfException)
        // to the same handler.
        mockMvc.perform(post("/api/hello").with(httpBasic("alice", "alice-password")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value(ProblemDetailsAccessDeniedHandler.CSRF));
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void theWebChainShowsItsAccessDeniedPage() throws Exception {
        // The handler FORWARDS to the page. MockMvc records the forward but does not follow it, so the test
        // checks the target; the page itself is tested below and on the real server.
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));
    }

    @Test
    @WithMockUser(username = "alice")
    void theAccessDeniedPageKeepsTheStatus403() throws Exception {
        mockMvc.perform(get("/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(
                        "Access denied. You are signed in, but this page is not for your account."));
    }

    @Test
    @WithMockUser(username = "bob", roles = {"USER", "ADMIN"})
    void anAdministratorSeesTheAdminPage() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string("Administration, signed in as bob."));
    }

    @Test
    @WithMockUser(username = "alice")
    void aPostWithoutCsrfTokenIsAlsoAccessDenied() throws Exception {
        // The CsrfFilter throws an AccessDeniedException subclass: the same handler answers.
        mockMvc.perform(post("/account/newsletter"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));
    }

    @Test
    @WithMockUser(username = "alice")
    void aPostWithCsrfTokenPasses() throws Exception {
        mockMvc.perform(post("/account/newsletter").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string("alice is now subscribed to the newsletter."));
    }
}
