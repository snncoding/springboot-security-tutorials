package com.snncoding.security.formlogin.complete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.13 Complete App: one customer, the whole life of an account, every step of module 02 in order.
 */
class UserJourneyTests extends WebTestSupport {

    @Test
    void henrysFirstWeek() throws Exception {
        String password = "correct horse battery";
        String newPassword = "a brand new passphrase";

        // 02.09: Henry registers.
        mockMvc.perform(post("/register").with(csrf())
                        .param("username", "henry").param("email", "henry@example.com")
                        .param("password", password).param("confirmPassword", password))
                .andExpect(redirectedUrl("/register/check-email"));

        // 02.04 + 02.11: before the link is opened, the login fails like any other.
        assertThat(formLogin("henry", password, null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/login?error");

        // 02.11: he opens the link of the mail.
        String verification = tokenIn(mailer.lastTo("henry@example.com").orElseThrow());
        mockMvc.perform(get("/verify").param("token", verification)).andExpect(redirectedUrl("/login?verified"));

        // 02.01 + 02.03 + 02.06: he wants his account page, logs in with "remember me", and is sent back to it.
        MockHttpSession browser = new MockHttpSession();
        mockMvc.perform(get("/account").session(browser)).andExpect(redirectedUrl("/login"));
        MvcResult login = formLogin("henry", password, browser, true);
        assertThat(login.getResponse().getRedirectedUrl()).endsWith("/account?continue");
        Cookie rememberMe = rememberMeCookie(login);

        // 02.06: the next morning the session is gone; the cookie logs him in.
        mockMvc.perform(get("/api/me").cookie(rememberMe))
                .andExpect(jsonPath("$.username").value("henry"))
                .andExpect(jsonPath("$.rememberMe").value(true));

        // 02.05: he logs out on the shared computer.
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        mockMvc.perform(post("/logout").session(session).cookie(rememberMe).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"));
        mockMvc.perform(get("/api/me").cookie(rememberMe)).andExpect(jsonPath("$.authenticated").value(false));

        // 02.10: a week later he has forgotten the password.
        mockMvc.perform(post("/password/forgot").with(csrf()).param("email", "henry@example.com"))
                .andExpect(redirectedUrl("/password/forgot?sent"));
        String reset = tokenIn(mailer.lastTo("henry@example.com").orElseThrow());
        mockMvc.perform(post("/password/reset").with(csrf())
                        .param("token", reset).param("password", newPassword).param("confirmPassword", newPassword))
                .andExpect(redirectedUrl("/login?reset"));

        // 02.08: the database has the new hash; the login checks it.
        assertThat(formLogin("henry", password, null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/login?error");
        MockHttpSession again = loginSession("henry", newPassword);
        mockMvc.perform(get("/account").session(again)).andExpect(status().isOk());
    }
}
