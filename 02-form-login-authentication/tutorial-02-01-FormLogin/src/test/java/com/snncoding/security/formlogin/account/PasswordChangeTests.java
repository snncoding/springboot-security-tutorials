package com.snncoding.security.formlogin.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import com.snncoding.security.formlogin.WebTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/** Changing the password while logged in: needs the current password and a real login. */
class PasswordChangeTests extends WebTestSupport {

    static final String NEW_PASSWORD = "alice has a new passphrase";

    @Test
    void theCurrentPasswordIsRequired() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(post("/account/password").session(session).with(csrf())
                        .param("currentPassword", "wrong-password")
                        .param("newPassword", NEW_PASSWORD).param("confirmPassword", NEW_PASSWORD))
                .andExpect(content().string(containsString("The current password is not correct.")));
    }

    @Test
    void theNewPasswordIsStored() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(post("/account/password").session(session).with(csrf())
                        .param("currentPassword", "alice-password")
                        .param("newPassword", NEW_PASSWORD).param("confirmPassword", NEW_PASSWORD))
                .andExpect(redirectedUrl("/account?passwordChanged"));

        assertThat(formLogin("alice", NEW_PASSWORD, null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/account");
    }

    @Test
    void otherRememberedBrowsersAreForgotten() throws Exception {
        formLogin("alice", "alice-password", null, true);
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(post("/account/password").session(session).with(csrf())
                .param("currentPassword", "alice-password")
                .param("newPassword", NEW_PASSWORD).param("confirmPassword", NEW_PASSWORD));

        assertThat(rememberMeRows("alice")).isZero();
    }
}
