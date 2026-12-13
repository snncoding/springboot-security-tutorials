package com.snncoding.security.completeapp.current;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * New in 01.09: where the SecurityContext lives between two requests.
 * <ul>
 *   <li>API chain (STATELESS): the context exists for one request and is never saved.</li>
 *   <li>Web chain: after a form login the context is saved in the HTTP session, under a fixed attribute
 *       name, and loaded again for the next request that brings the session cookie.</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityContextStorageTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theApiChainCreatesNoSession() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/me").with(httpBasic("alice", "alice-password")))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void theNextApiRequestIsAnonymousAgain() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("alice", "alice-password"))).andExpect(status().isOk());
        // No session, no cookie, no saved context: the second request must log in again.
        mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void theWebChainSavesTheContextInTheSession() throws Exception {
        MvcResult login = mockMvc.perform(formLogin().user("alice").password("alice-password"))
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername("alice"))
                .andReturn();

        HttpSession session = login.getRequest().getSession(false);
        assertThat(session).isNotNull();
        Object saved = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        assertThat(saved).isInstanceOf(SecurityContext.class);
        assertThat(((SecurityContext) saved).getAuthentication().getName()).isEqualTo("alice");

        // The next request brings the session: the context is loaded again, no password needed.
        mockMvc.perform(get("/account").session((MockHttpSession) session))
                .andExpect(status().isOk())
                .andExpect(content().string("Your account, alice. Authorities: ROLE_USER."));
    }

    @Test
    void theContextIsClearedWhenTheRequestEnds() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("alice", "alice-password"))).andExpect(status().isOk());
        // The SecurityContextHolderFilter clears the ThreadLocal in a finally block. Nothing leaks to the
        // next request that this (test) thread handles.
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
