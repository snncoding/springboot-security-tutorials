package com.snncoding.security.formlogin.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.01 Default Login: what form login does for every application, before any customisation.
 * The redirect to the login page, the saved request, the session that keeps the login, and the new session id.
 */
class DefaultLoginBehaviourTests extends WebTestSupport {

    @Test
    void anonymousVisitorIsSentToTheLoginPage() throws Exception {
        mockMvc.perform(get("/account"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"))
                .andExpect(unauthenticated());
    }

    @Test
    void theRequestedPageIsSavedAndReplayedAfterLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(get("/account").session(session)).andExpect(status().isFound());

        MvcResult login = formLogin("alice", "alice-password", session, false);

        // The RequestCache remembered /account; "?continue" marks the replayed request.
        assertThat(login.getResponse().getRedirectedUrl()).endsWith("/account?continue");
    }

    @Test
    void theLoginIsKeptInTheSession() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        assertThat(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
                .as("the SecurityContext is stored in the HTTP session").isNotNull();
        mockMvc.perform(get("/account").session(session))
                .andExpect(status().isOk())
                .andExpect(authenticated().withUsername("alice"));
    }

    @Test
    void aFormLoginAddsThePasswordFactor() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(get("/api/me").session(session))
                .andExpect(jsonPath("$.authenticationType").value("UsernamePasswordAuthenticationToken"))
                .andExpect(jsonPath("$.authorities[0]").value("FACTOR_PASSWORD"))
                .andExpect(jsonPath("$.authorities[1]").value("ROLE_USER"));
    }

    @Test
    void withoutTheSessionTheNextRequestIsAnonymousAgain() throws Exception {
        loginSession("alice", "alice-password");

        // A new browser (no cookie): nothing connects it to alice's login.
        mockMvc.perform(get("/api/me"))
                .andExpect(jsonPath("$.authenticated").value(false));
    }

    @Test
    void publicPagesNeedNoLogin() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk());
        mockMvc.perform(get("/password/forgot")).andExpect(status().isOk());
        mockMvc.perform(get("/css/bookshop.css")).andExpect(status().isOk());
    }

    @Test
    void anUnknownPageIsAlsoProtected() throws Exception {
        // anyRequest().authenticated(): deny by default.
        mockMvc.perform(get("/orders")).andExpect(redirectedUrl("/login"));
    }
}
