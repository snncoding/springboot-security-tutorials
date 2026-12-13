package com.snncoding.security.formlogin.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 02.10 Password Reset: a mailed one-time link lets the user choose a new password.
 */
class PasswordResetTests extends WebTestSupport {

    static final String NEW_PASSWORD = "a brand new passphrase";

    private String requestResetFor(String email) throws Exception {
        mockMvc.perform(post("/password/forgot").with(csrf()).param("email", email))
                .andExpect(redirectedUrl("/password/forgot?sent"));
        return tokenIn(mailer.lastTo(email).orElseThrow());
    }

    private ResultActions reset(String token, String password, String confirm) throws Exception {
        return mockMvc.perform(post("/password/reset").with(csrf())
                .param("token", token).param("password", password).param("confirmPassword", confirm));
    }

    @Test
    void anUnknownAddressGetsTheSameAnswerAndNoMail() throws Exception {
        mockMvc.perform(post("/password/forgot").with(csrf()).param("email", "nobody@example.com"))
                .andExpect(redirectedUrl("/password/forgot?sent"));
        assertThat(mailer.sent()).isEmpty();
    }

    @Test
    void aKnownAddressGetsALink() throws Exception {
        String token = requestResetFor("alice@bookshop.example");

        assertThat(mailer.lastTo("alice@bookshop.example").orElseThrow().body())
                .contains("http://localhost:8080/password/reset?token=" + token);
    }

    @Test
    void theLinkOpensTheFormWithTheTokenInAHiddenField() throws Exception {
        String token = requestResetFor("alice@bookshop.example");

        mockMvc.perform(get("/password/reset").param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Choose a new password")))
                .andExpect(content().string(containsString("type=\"hidden\" id=\"token\" name=\"token\" value=\"" + token)));
    }

    @Test
    void theNewPasswordWorksAndTheOldOneNoLonger() throws Exception {
        String token = requestResetFor("alice@bookshop.example");

        reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(redirectedUrl("/login?reset"));

        assertThat(formLogin("alice", "alice-password", null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/login?error");
        assertThat(formLogin("alice", NEW_PASSWORD, null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/account");
    }

    @Test
    void theLinkWorksOnlyOnce() throws Exception {
        String token = requestResetFor("alice@bookshop.example");
        reset(token, NEW_PASSWORD, NEW_PASSWORD);

        reset(token, "yet another passphrase", "yet another passphrase")
                .andExpect(content().string(containsString("This link is not valid")));
        mockMvc.perform(get("/password/reset").param("token", token))
                .andExpect(content().string(containsString("This link is not valid")));
    }

    @Test
    void anExpiredLinkDoesNotWork() throws Exception {
        String token = requestResetFor("alice@bookshop.example");
        expireAllTokens();

        reset(token, NEW_PASSWORD, NEW_PASSWORD)
                .andExpect(content().string(containsString("This link is not valid")));
    }

    @Test
    void aVerificationTokenCannotResetAPassword() throws Exception {
        mockMvc.perform(post("/verify/resend").with(csrf()).param("email", "gina@bookshop.example"));
        String verificationToken = tokenIn(mailer.lastTo("gina@bookshop.example").orElseThrow());

        mockMvc.perform(get("/password/reset").param("token", verificationToken))
                .andExpect(content().string(containsString("This link is not valid")));
    }

    @Test
    void theRulesOfTheNewPasswordAreChecked() throws Exception {
        String token = requestResetFor("alice@bookshop.example");

        reset(token, "short", "short")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The password needs 12 to 128 characters.")));
        // The token was not spent by the failed attempt.
        reset(token, NEW_PASSWORD, NEW_PASSWORD).andExpect(redirectedUrl("/login?reset"));
    }

    @Test
    void aResetForgetsEveryRememberedBrowser() throws Exception {
        Cookie rememberMe = rememberMeCookie(formLogin("alice", "alice-password", null, true));
        assertThat(rememberMeRows("alice")).isEqualTo(1);

        reset(requestResetFor("alice@bookshop.example"), NEW_PASSWORD, NEW_PASSWORD);

        assertThat(rememberMeRows("alice")).isZero();
        mockMvc.perform(get("/api/me").cookie(rememberMe))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.authenticated")
                        .value(false));
    }

    @Test
    void aResetAlsoVerifiesTheAddress() throws Exception {
        reset(requestResetFor("gina@bookshop.example"), NEW_PASSWORD, NEW_PASSWORD);

        assertThat(formLogin("gina", NEW_PASSWORD, null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/account");
    }

    @Test
    void onlyTheNewestLinkWorks() throws Exception {
        String first = requestResetFor("alice@bookshop.example");
        String second = requestResetFor("alice@bookshop.example");

        reset(first, NEW_PASSWORD, NEW_PASSWORD).andExpect(content().string(containsString("This link is not valid")));
        reset(second, NEW_PASSWORD, NEW_PASSWORD).andExpect(redirectedUrl("/login?reset"));
    }
}
