package com.snncoding.security.formlogin.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.snncoding.security.formlogin.WebTestSupport;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 02.11 Account Verification: the link in the mail activates the account, once.
 */
class AccountVerificationTests extends WebTestSupport {

    @Autowired
    private UserAccountRepository users;

    private String registerHenry() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                .param("username", "henry").param("email", "henry@example.com")
                .param("password", RegistrationTests.PASSWORD).param("confirmPassword", RegistrationTests.PASSWORD));
        return tokenIn(mailer.lastTo("henry@example.com").orElseThrow());
    }

    @Test
    void theLinkVerifiesTheAccountAndTheUserCanLogIn() throws Exception {
        String token = registerHenry();

        mockMvc.perform(get("/verify").param("token", token))
                .andExpect(redirectedUrl("/login?verified"));

        assertThat(users.findByUsername("henry").orElseThrow().isEmailVerified()).isTrue();
        assertThat(formLogin("henry", RegistrationTests.PASSWORD, null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/account");
    }

    @Test
    void theLinkWorksOnlyOnce() throws Exception {
        String token = registerHenry();
        mockMvc.perform(get("/verify").param("token", token));

        mockMvc.perform(get("/verify").param("token", token))
                .andExpect(content().string(containsString("This link is not valid")));
    }

    @Test
    void anExpiredLinkDoesNotWork() throws Exception {
        String token = registerHenry();
        expireAllTokens();

        mockMvc.perform(get("/verify").param("token", token))
                .andExpect(content().string(containsString("This link is not valid")));
        assertThat(users.findByUsername("henry").orElseThrow().isEmailVerified()).isFalse();
    }

    @Test
    void aMadeUpTokenDoesNotWork() throws Exception {
        mockMvc.perform(get("/verify").param("token", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"))
                .andExpect(content().string(containsString("This link is not valid")));
        mockMvc.perform(get("/verify"))
                .andExpect(content().string(containsString("This link is not valid")));
    }

    @Test
    void resendSendsANewLinkAndCancelsTheOldOne() throws Exception {
        String first = registerHenry();

        mockMvc.perform(post("/verify/resend").with(csrf()).param("email", "henry@example.com"))
                .andExpect(redirectedUrl("/register/check-email"));
        String second = tokenIn(mailer.lastTo("henry@example.com").orElseThrow());

        assertThat(second).isNotEqualTo(first);
        mockMvc.perform(get("/verify").param("token", first))
                .andExpect(content().string(containsString("This link is not valid")));
        mockMvc.perform(get("/verify").param("token", second))
                .andExpect(redirectedUrl("/login?verified"));
    }

    @Test
    void resendForAVerifiedOrUnknownAddressSendsNothingButLooksTheSame() throws Exception {
        mockMvc.perform(post("/verify/resend").with(csrf()).param("email", "alice@bookshop.example"))
                .andExpect(redirectedUrl("/register/check-email"));
        mockMvc.perform(post("/verify/resend").with(csrf()).param("email", "nobody@example.com"))
                .andExpect(redirectedUrl("/register/check-email"));

        assertThat(mailer.sent()).isEmpty();
    }

    @Test
    void ginaCanVerifyWithAResentLink() throws Exception {
        mockMvc.perform(post("/verify/resend").with(csrf()).param("email", "gina@bookshop.example"));
        String token = tokenIn(mailer.lastTo("gina@bookshop.example").orElseThrow());

        mockMvc.perform(get("/verify").param("token", token)).andExpect(redirectedUrl("/login?verified"));
        assertThat(formLogin("gina", "gina-password", null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/account");
    }
}
