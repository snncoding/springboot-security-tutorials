package com.snncoding.security.formlogin.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.snncoding.security.formlogin.WebTestSupport;
import com.snncoding.security.formlogin.security.LoginFailureHandler;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.03 Success Handler: where the browser goes after a correct login, and what is recorded.
 */
class LoginSuccessHandlerTests extends WebTestSupport {

    @Autowired
    private UserAccountRepository users;

    @Test
    void aCustomerLandsOnTheAccountPage() throws Exception {
        MvcResult login = formLogin("alice", "alice-password", null, false);
        assertThat(login.getResponse().getRedirectedUrl()).isEqualTo("/account");
    }

    @Test
    void anAdministratorLandsOnTheAdminPage() throws Exception {
        MvcResult login = formLogin("bob", "bob-password", null, false);
        assertThat(login.getResponse().getRedirectedUrl()).isEqualTo("/admin");
    }

    @Test
    void theSavedRequestWinsOverTheRoleStartPage() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(get("/support").session(session));

        MvcResult login = formLogin("bob", "bob-password", session, false);

        assertThat(login.getResponse().getRedirectedUrl()).endsWith("/support?continue");
    }

    @Test
    void theTimeOfTheLoginIsStored() throws Exception {
        assertThat(users.findByUsername("dave").orElseThrow().getLastLoginAt()).isNull();

        formLogin("dave", "dave-password", null, false);

        assertThat(users.findByUsername("dave").orElseThrow().getLastLoginAt()).isNotNull();
    }

    @Test
    void theUserNameOfAFailedAttemptIsForgottenAfterSuccess() throws Exception {
        MockHttpSession session = new MockHttpSession();
        formLogin("alice", "wrong-password", session, false);
        assertThat(session.getAttribute(LoginFailureHandler.LAST_USERNAME)).isEqualTo("alice");

        MvcResult login = formLogin("alice", "alice-password", session, false);

        assertThat(login.getRequest().getSession(false).getAttribute(LoginFailureHandler.LAST_USERNAME)).isNull();
    }

    @Test
    void aFailedLoginDoesNotStoreATime() throws Exception {
        formLogin("erin", "wrong-password", null, false);
        assertThat(users.findByUsername("erin").orElseThrow().getLastLoginAt()).isNull();
    }
}
