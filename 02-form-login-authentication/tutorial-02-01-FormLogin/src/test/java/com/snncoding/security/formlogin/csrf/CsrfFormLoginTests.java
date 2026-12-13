package com.snncoding.security.formlogin.csrf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.12 CSRF in Form Login: why the hidden _csrf field is in every form.
 * <p>
 * These tests use the token the way a browser does: read it from the page, send it back with the form.
 * Module 15 covers CSRF in full (attacker pages, cookie tokens for single-page apps, BREACH, SameSite).
 */
class CsrfFormLoginTests extends WebTestSupport {

    private static final Pattern CSRF_FIELD = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    private static String csrfField(MvcResult page) throws Exception {
        Matcher matcher = CSRF_FIELD.matcher(page.getResponse().getContentAsString());
        assertThat(matcher.find()).as("hidden _csrf field").isTrue();
        return matcher.group(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/login", "/register", "/password/forgot", "/verify/resend"})
    void everyPublicFormCarriesTheToken(String page) throws Exception {
        mockMvc.perform(get(page))
                .andExpect(content().string(containsString("type=\"hidden\" name=\"_csrf\"")));
    }

    @Test
    void theAccountPageFormsCarryTheTokenToo() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");
        String html = mockMvc.perform(get("/account").session(session)).andReturn().getResponse().getContentAsString();

        // The newsletter form and the logout form in the navigation bar.
        assertThat(CSRF_FIELD.matcher(html).results().count()).isEqualTo(2);
    }

    @Test
    void theLoginFormWithTheTokenFromThePageWorks() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String token = csrfField(mockMvc.perform(get("/login").session(session)).andReturn());

        mockMvc.perform(post("/login").session(session)
                        .param("username", "alice").param("password", "alice-password").param("_csrf", token))
                .andExpect(redirectedUrl("/account"));
    }

    @Test
    void aLoginWithoutTokenIsRefusedBeforeThePasswordIsChecked() throws Exception {
        mockMvc.perform(post("/login").param("username", "alice").param("password", "alice-password"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"))
                .andExpect(unauthenticated());
    }

    @Test
    void aTokenFromAnotherSessionIsRefused() throws Exception {
        String foreignToken = csrfField(mockMvc.perform(get("/login")).andReturn());

        // The attacker's own token, sent with the victim's session: it does not match.
        mockMvc.perform(post("/login").session(new MockHttpSession())
                        .param("username", "alice").param("password", "alice-password").param("_csrf", foreignToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void theTokenIsKeptInTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(get("/login").session(session));

        CsrfToken stored = (CsrfToken) session.getAttribute(
                HttpSessionCsrfTokenRepository.class.getName().concat(".CSRF_TOKEN"));
        assertThat(stored).isNotNull();
        assertThat(stored.getParameterName()).isEqualTo("_csrf");
        assertThat(stored.getHeaderName()).isEqualTo("X-CSRF-TOKEN");
    }

    @Test
    void thePageShowsAMaskedValueThatChangesOnEveryPage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String first = csrfField(mockMvc.perform(get("/login").session(session)).andReturn());
        String second = csrfField(mockMvc.perform(get("/login").session(session)).andReturn());

        // XorCsrfTokenRequestAttributeHandler: same secret, new random mask (BREACH protection, module 15).
        assertThat(first).isNotEqualTo(second);
        mockMvc.perform(post("/login").session(session)
                        .param("username", "alice").param("password", "alice-password").param("_csrf", first))
                .andExpect(redirectedUrl("/account"));
    }

    @Test
    void theTokenChangesAtLogin() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String beforeLogin = csrfField(mockMvc.perform(get("/login").session(session)).andReturn());
        MvcResult login = mockMvc.perform(post("/login").session(session)
                        .param("username", "alice").param("password", "alice-password").param("_csrf", beforeLogin))
                .andReturn();
        MockHttpSession loggedIn = (MockHttpSession) login.getRequest().getSession(false);

        // The token of the login page no longer works: CsrfAuthenticationStrategy replaced it.
        mockMvc.perform(post("/account/newsletter").session(loggedIn).param("_csrf", beforeLogin))
                .andExpect(status().isForbidden());
        String afterLogin = csrfField(mockMvc.perform(get("/account").session(loggedIn)).andReturn());
        mockMvc.perform(post("/account/newsletter").session(loggedIn).param("_csrf", afterLogin))
                .andExpect(redirectedUrl("/account?subscribed"));
    }

    @Test
    void aFormThatChangesSomethingNeedsTheToken() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(post("/account/newsletter").session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/account/newsletter").session(session).with(csrf()))
                .andExpect(redirectedUrl("/account?subscribed"));
    }

    @Test
    void getRequestsNeedNoToken() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");
        // GET must never change anything; that is why it is not protected.
        mockMvc.perform(get("/account").session(session)).andExpect(status().isOk());
    }

    @Test
    void theTokenCanAlsoTravelInAHeader() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(post("/account/newsletter").session(session).with(csrf().asHeader()))
                .andExpect(redirectedUrl("/account?subscribed"));
    }
}
