package com.snncoding.security.formlogin.complete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.snncoding.security.formlogin.WebTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.13 Complete App: the access matrix of the website, with REAL form logins against the database.
 * <p>
 * One row per user, one column per page. "login" means a redirect to the login page.
 * carol (disabled), frank (locked) and gina (not verified) cannot log in, so they see what anonymous sees.
 */
class AccessMatrixTests extends WebTestSupport {

    @ParameterizedTest(name = "{0}: / {1}, /account {2}, /account/password {3}, /support {4}, /admin {5}")
    @CsvSource({
            "anonymous, 200, login, login, login, login",
            "alice,     200, 200,   200,   403,   403",
            "bob,       200, 200,   200,   200,   200",
            "dave,      200, 200,   200,   200,   403",
            "erin,      200, 200,   200,   403,   403",
            "carol,     200, login, login, login, login",
            "frank,     200, login, login, login, login",
            "gina,      200, login, login, login, login"
    })
    void matrix(String user, String home, String account, String password, String support, String admin)
            throws Exception {
        MockHttpSession session = new MockHttpSession();
        if (!"anonymous".equals(user)) {
            String secret = "erin".equals(user) ? "bücher:2026" : user + "-password";
            MvcResult login = formLogin(user, secret, session, false);
            session = (MockHttpSession) login.getRequest().getSession(false);
        }
        assertThat(outcome("/", session)).isEqualTo(home);
        assertThat(outcome("/account", session)).isEqualTo(account);
        assertThat(outcome("/account/password", session)).isEqualTo(password);
        assertThat(outcome("/support", session)).isEqualTo(support);
        assertThat(outcome("/admin", session)).isEqualTo(admin);
    }

    @ParameterizedTest(name = "remembered {0}: /account {1}, /account/password {2}, /support {3}, /admin {4}")
    @CsvSource({
            "alice, 200, login, login, login",
            "bob,   200, login, 200,   200",
            "dave,  200, login, 200,   login"
    })
    void rememberedMatrix(String user, String account, String password, String support, String admin)
            throws Exception {
        // Only the remember-me cookie, no session: authenticated(), but never fullyAuthenticated().
        Cookie cookie = rememberMeCookie(formLogin(user, user + "-password", null, true));

        assertThat(outcome("/account", cookie)).isEqualTo(account);
        assertThat(outcome("/account/password", cookie)).isEqualTo(password);
        assertThat(outcome("/support", cookie)).isEqualTo(support);
        assertThat(outcome("/admin", cookie)).isEqualTo(admin);
    }

    private String outcome(String path, Cookie rememberMe) throws Exception {
        MvcResult result = mockMvc.perform(get(path).cookie(rememberMe)).andReturn();
        // Every use replaces the token: the browser keeps the new cookie.
        Cookie renewed = result.getResponse().getCookie("remember-me");
        if (renewed != null) {
            rememberMe.setValue(renewed.getValue());
        }
        return describe(result);
    }

    private String outcome(String path, MockHttpSession session) throws Exception {
        return describe(mockMvc.perform(get(path).session(session)).andReturn());
    }

    private static String describe(MvcResult result) {
        int status = result.getResponse().getStatus();
        if (status == 302 && result.getResponse().getRedirectedUrl().endsWith("/login")) {
            return "login";
        }
        return String.valueOf(status);
    }
}
