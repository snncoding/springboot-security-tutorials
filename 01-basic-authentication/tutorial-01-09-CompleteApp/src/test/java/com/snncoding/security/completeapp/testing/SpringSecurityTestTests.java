package com.snncoding.security.completeapp.testing;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

/**
 * New in 01.09: a tour of spring-security-test, one tool per test.
 * <p>
 * Two families:
 * <ul>
 *   <li><b>Pretend</b>: {@code @WithMockUser}, {@code @WithUserDetails}, {@code user(...)}, {@code anonymous()}
 *       put an Authentication straight into the SecurityContext. No password is checked, no login filter
 *       runs. Use them to test AUTHORIZATION: "may a caller with these roles do this?"</li>
 *   <li><b>Real</b>: {@code httpBasic(...)}, {@code formLogin()}, {@code csrf()} build the request a real
 *       client would send. The login filters, the AuthenticationManager and the password encoder all run.
 *       Use them to test AUTHENTICATION.</li>
 * </ul>
 * {@code @AutoConfigureMockMvc} applies Spring Security's MockMvc support, so every request runs through the
 * real FilterChainProxy.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SpringSecurityTestTests {

    @Autowired
    private MockMvc mockMvc;

    // ---------- Pretend: the SecurityContext is set, nothing is checked ----------

    @Test
    @WithMockUser
    void withMockUserIsUserWithRoleUser() throws Exception {
        // Defaults: name "user", password "password", ROLE_USER. "user" does not exist in our store!
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("user"))
                .andExpect(jsonPath("$.roles[0]").value("USER"));
    }

    @Test
    @WithMockUser(username = "nobody-in-the-store", roles = "ADMIN")
    void withMockUserNeedsNoStoredUser() throws Exception {
        mockMvc.perform(get("/api/admin/report")).andExpect(status().isOk());
    }

    @Test
    @WithUserDetails("dave")
    void withUserDetailsLoadsTheRealUserFromTheUserDetailsService() throws Exception {
        // The user, roles and flags come from UserConfig; the password is not checked.
        mockMvc.perform(get("/api/me/account"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("dave"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_SUPPORT"));
    }

    @Test
    @WithAnonymousUser
    void withAnonymousUserIsTheAnonymousCaller() throws Exception {
        mockMvc.perform(get("/api/hello")).andExpect(status().isUnauthorized());
    }

    @Test
    void userPostProcessorDoesTheSameForOneRequest() throws Exception {
        mockMvc.perform(get("/api/support/tickets").with(user("dave").roles("SUPPORT")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/support/tickets").with(user("alice").roles("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void anonymousPostProcessorOverridesTheAnnotationForOneRequest() throws Exception {
        mockMvc.perform(get("/api/admin/report").with(anonymous())).andExpect(status().isUnauthorized());
    }

    // ---------- Real: the request carries credentials, the filters check them ----------

    @Test
    void httpBasicSendsARealHeader() throws Exception {
        mockMvc.perform(get("/api/hello").with(httpBasic("alice", "alice-password")))
                .andExpect(status().isOk())
                .andExpect(authenticated().withUsername("alice").withRoles("USER"));
    }

    @Test
    void httpBasicWithAWrongPasswordFails() throws Exception {
        mockMvc.perform(get("/api/hello").with(httpBasic("alice", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(unauthenticated());
    }

    @Test
    void httpBasicHandlesTheColonAndTheUmlaut() throws Exception {
        mockMvc.perform(get("/api/me").with(httpBasic("erin", "bücher:2026")))
                .andExpect(status().isOk());
    }

    @Test
    void formLoginPostsTheLoginFormWithACsrfToken() throws Exception {
        mockMvc.perform(formLogin().user("bob").password("bob-password"))
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername("bob").withRoles("USER", "ADMIN"));
    }

    @Test
    void formLoginWithAWrongPasswordFails() throws Exception {
        mockMvc.perform(formLogin().user("bob").password("wrong"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    void thePartnerAccountCannotUseTheLoginForm() throws Exception {
        // The web chain's people-only manager of 01.07.
        mockMvc.perform(formLogin().user("partner").password("partner-password"))
                .andExpect(unauthenticated());
    }

    @Test
    @WithMockUser
    void logoutPostsWithACsrfToken() throws Exception {
        mockMvc.perform(logout()).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    @WithMockUser
    void csrfAddsAValidTokenToAPost() throws Exception {
        mockMvc.perform(post("/account/newsletter").with(csrf())).andExpect(status().isOk());
    }

    @Test
    @WithMockUser
    void csrfUseInvalidTokenProvesTheProtection() throws Exception {
        mockMvc.perform(post("/account/newsletter").with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());
    }
}
