package com.snncoding.security.formlogin.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import com.snncoding.security.formlogin.WebTestSupport;
import com.snncoding.security.formlogin.security.LoginFailureHandler;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.WebAttributes;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.04 Failure Handler: every refused login looks the same to the user. The reason is only in the log.
 */
@ExtendWith(OutputCaptureExtension.class)
class LoginFailureHandlerTests extends WebTestSupport {

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource({
            "alice, wrong-password, BadCredentialsException",
            "ghost, ghost-password, BadCredentialsException",
            "carol, carol-password, DisabledException",
            "frank, frank-password, LockedException",
            "gina,  gina-password,  DisabledException"
    })
    void everyFailureRedirectsToTheSamePage(String username, String password, String reason,
                                            CapturedOutput output) throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult result = formLogin(username, password, session, false);

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/login?error");
        // The log knows why. The user never does.
        assertThat(output).contains("LOGIN failed: user=" + username + " reason=" + reason);
        mockMvc.perform(get("/login").param("error", "").session(session))
                .andExpect(content().string(containsString("Invalid username or password.")))
                .andExpect(content().string(not(containsString("locked"))))
                .andExpect(content().string(not(containsString("disabled"))));
    }

    @Test
    void theUserNameIsKeptForTheForm() throws Exception {
        MockHttpSession session = new MockHttpSession();
        formLogin("alice", "wrong-password", session, false);

        mockMvc.perform(get("/login").param("error", "").session(session))
                .andExpect(content().string(containsString("value=\"alice\"")));
    }

    @Test
    void thePasswordIsNeverKept() throws Exception {
        MockHttpSession session = new MockHttpSession();
        formLogin("alice", "wrong-password", session, false);

        for (String name : Collections.list(session.getAttributeNames())) {
            assertThat(String.valueOf(session.getAttribute(name))).doesNotContain("wrong-password");
        }
        mockMvc.perform(get("/login").param("error", "").session(session))
                .andExpect(content().string(not(containsString("wrong-password"))));
    }

    @Test
    void ourHandlerDoesNotStoreTheExceptionInTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        formLogin("frank", "frank-password", session, false);

        // Spring's default handler would store a LockedException under SPRING_SECURITY_LAST_EXCEPTION.
        assertThat(session.getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION)).isNull();
    }
}
