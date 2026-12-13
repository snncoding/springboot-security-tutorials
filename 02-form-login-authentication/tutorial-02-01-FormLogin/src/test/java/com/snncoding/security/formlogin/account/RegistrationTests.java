package com.snncoding.security.formlogin.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import com.snncoding.security.formlogin.mail.MailMessage;
import com.snncoding.security.formlogin.user.UserAccount;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 02.09 Registration: a new account is stored with a hashed password, the role USER, and email_verified=false.
 */
class RegistrationTests extends WebTestSupport {

    static final String PASSWORD = "correct horse battery";

    @Autowired
    private UserAccountRepository users;

    private ResultActions register(String username, String email, String password, String confirm)
            throws Exception {
        return mockMvc.perform(post("/register")
                .param("username", username)
                .param("email", email)
                .param("password", password)
                .param("confirmPassword", confirm)
                .with(csrf()));
    }

    @Test
    void aValidRegistrationStoresAnUnverifiedUser() throws Exception {
        register("henry", "Henry@Example.com", PASSWORD, PASSWORD)
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/register/check-email"));

        UserAccount henry = users.findByUsername("henry").orElseThrow();
        assertThat(henry.getEmail()).isEqualTo("henry@example.com");
        assertThat(henry.getPassword()).startsWith("{bcrypt}$2a$10$").doesNotContain(PASSWORD);
        assertThat(henry.getAuthorities()).containsExactly("ROLE_USER");
        assertThat(henry.isEmailVerified()).isFalse();
        assertThat(henry.canLogIn()).isFalse();
    }

    @Test
    void aVerificationMailIsSent() throws Exception {
        register("henry", "henry@example.com", PASSWORD, PASSWORD);

        MailMessage mail = mailer.lastTo("henry@example.com").orElseThrow();
        assertThat(mail.subject()).isEqualTo("Verify your email address");
        assertThat(mail.body()).contains("http://localhost:8080/verify?token=");
        assertThat(tokenIn(mail)).hasSize(43);
    }

    @Test
    void theNewUserCannotLogInBeforeVerifying() throws Exception {
        register("henry", "henry@example.com", PASSWORD, PASSWORD);

        assertThat(formLogin("henry", PASSWORD, null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/login?error");
    }

    @Test
    void aTakenUserNameIsReportedOnTheForm() throws Exception {
        register("alice", "new-alice@example.com", PASSWORD, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("This user name is taken.")));
        assertThat(mailer.sent()).isEmpty();
    }

    @Test
    void aTakenEmailLooksLikeSuccessAndWarnsTheOwner() throws Exception {
        register("alice2", "alice@bookshop.example", PASSWORD, PASSWORD)
                .andExpect(redirectedUrl("/register/check-email"));

        assertThat(users.findByUsername("alice2")).isEmpty();
        assertThat(mailer.lastTo("alice@bookshop.example").orElseThrow().subject())
                .isEqualTo("Someone tried to register with your address");
    }

    @Test
    void theFormRulesAreChecked() throws Exception {
        register("H", "not-an-email", "short", "other")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The user name needs 3 to 50 characters.")))
                .andExpect(content().string(containsString("This is not an email address.")))
                .andExpect(content().string(containsString("The password needs 12 to 128 characters.")))
                .andExpect(content().string(containsString("The two passwords are not the same.")));
        assertThat(users.findByUsername("H")).isEmpty();
    }

    @Test
    void thePasswordMustNotContainTheUserName() throws Exception {
        register("henry", "henry@example.com", "henry-is-great-2026", "henry-is-great-2026")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The password must not contain the user name.")));
    }

    @Test
    void passwordsAreNeverSentBackToTheBrowser() throws Exception {
        register("henry", "henry@example.com", PASSWORD, "something else entirely")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"henry\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString(PASSWORD))));
    }

    @Test
    void registeringNeedsTheCsrfToken() throws Exception {
        mockMvc.perform(post("/register")
                        .param("username", "henry").param("email", "henry@example.com")
                        .param("password", PASSWORD).param("confirmPassword", PASSWORD))
                .andExpect(status().isForbidden());
        assertThat(users.findByUsername("henry")).isEmpty();
    }
}
