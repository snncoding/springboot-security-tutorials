package com.snncoding.security.formlogin.logout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.05 Logout: only a POST with a CSRF token logs out; the session ends and both cookies are deleted.
 */
@ExtendWith(OutputCaptureExtension.class)
class LogoutTests extends WebTestSupport {

    @Test
    void postWithTokenLogsOut(CapturedOutput output) throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(cookie().maxAge("JSESSIONID", 0))
                .andExpect(cookie().maxAge("remember-me", 0))
                .andExpect(unauthenticated());

        assertThat(session.isInvalid()).as("the session is invalidated").isTrue();
        assertThat(output).contains("LOGOUT: user=alice");
    }

    @Test
    void getShowsTheConfirmationPageAndDoesNotLogOut() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(get("/logout").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Do you want to log out")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        mockMvc.perform(get("/account").session(session)).andExpect(authenticated().withUsername("alice"));
    }

    @Test
    void postWithoutTokenIsRefusedAndTheUserStaysLoggedIn() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        // A forged logout from another website has no token (02.12).
        mockMvc.perform(post("/logout").session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/account").session(session)).andExpect(status().isOk());
    }

    @Test
    void logoutForgetsTheRememberedBrowser() throws Exception {
        MvcResult login = formLogin("alice", "alice-password", new MockHttpSession(), true);
        Cookie rememberMe = rememberMeCookie(login);
        assertThat(rememberMeRows("alice")).isEqualTo(1);

        mockMvc.perform(post("/logout").session((MockHttpSession) login.getRequest().getSession(false))
                        .cookie(rememberMe).with(csrf()))
                .andExpect(cookie().maxAge("remember-me", 0));

        assertThat(rememberMeRows("alice")).as("PersistentTokenBasedRememberMeServices.logout").isZero();
        // The old cookie no longer logs in.
        mockMvc.perform(get("/api/me").cookie(rememberMe)).andExpect(unauthenticated());
    }

    @Test
    void logoutOfAnAnonymousVisitorIsHarmless() throws Exception {
        mockMvc.perform(post("/logout").with(csrf()))
                .andExpect(redirectedUrl("/login?logout"));
    }
}
