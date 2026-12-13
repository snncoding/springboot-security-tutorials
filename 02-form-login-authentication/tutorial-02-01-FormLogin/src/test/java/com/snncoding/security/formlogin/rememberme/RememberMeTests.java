package com.snncoding.security.formlogin.rememberme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.RememberMeAuthenticationToken;
import org.springframework.security.web.authentication.rememberme.CookieTheftException;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 02.06 Remember Me: a cookie that logs the browser in again after the session is gone.
 */
class RememberMeTests extends WebTestSupport {

    @Test
    void withoutTheCheckboxThereIsNoCookie() throws Exception {
        MvcResult login = formLogin("alice", "alice-password", null, false);

        assertThat(rememberMeCookie(login)).isNull();
        assertThat(rememberMeRows("alice")).isZero();
    }

    @Test
    void theCheckboxSetsACookieAndStoresARow() throws Exception {
        MvcResult login = formLogin("alice", "alice-password", null, true);

        Cookie cookie = rememberMeCookie(login);
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getMaxAge()).isEqualTo(14 * 24 * 60 * 60);
        assertThat(rememberMeRows("alice")).isEqualTo(1);
    }

    @Test
    void theCookieAloneLogsTheBrowserIn() throws Exception {
        Cookie cookie = rememberMeCookie(formLogin("alice", "alice-password", null, true));

        // A new browser session: no JSESSIONID, only the remember-me cookie.
        mockMvc.perform(get("/account").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(authenticated().withUsername("alice")
                        .withAuthentication(auth -> assertThat(auth).isInstanceOf(RememberMeAuthenticationToken.class)));
    }

    @Test
    void aRememberedLoginHasNoPasswordFactor() throws Exception {
        Cookie cookie = rememberMeCookie(formLogin("alice", "alice-password", null, true));

        mockMvc.perform(get("/api/me").cookie(cookie))
                .andExpect(jsonPath("$.rememberMe").value(true))
                .andExpect(jsonPath("$.authenticationType").value("RememberMeAuthenticationToken"))
                .andExpect(jsonPath("$.authorities.length()").value(1))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_USER"));
    }

    @Test
    void everyUseReplacesTheTokenButKeepsTheSeries() throws Exception {
        Cookie first = rememberMeCookie(formLogin("alice", "alice-password", null, true));
        Map<String, Object> before = jdbc.queryForMap("select series, token from persistent_logins where username = 'alice'");

        MvcResult use = mockMvc.perform(get("/api/me").cookie(first)).andReturn();

        Cookie second = use.getResponse().getCookie("remember-me");
        Map<String, Object> after = jdbc.queryForMap("select series, token from persistent_logins where username = 'alice'");
        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        assertThat(after.get("SERIES")).isEqualTo(before.get("SERIES"));
        assertThat(after.get("TOKEN")).isNotEqualTo(before.get("TOKEN"));
    }

    @Test
    void sensitivePagesNeedTheRealPassword() throws Exception {
        Cookie cookie = rememberMeCookie(formLogin("alice", "alice-password", null, true));

        // fullyAuthenticated(): a remembered login is sent to the login page.
        mockMvc.perform(get("/account/password").cookie(cookie))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void afterARealLoginTheSensitivePageOpens() throws Exception {
        MockHttpSession session = loginSession("alice", "alice-password");

        mockMvc.perform(get("/account/password").session(session)).andExpect(status().isOk());
    }

    @Test
    void aStolenCookieUsedAfterTheOwnerIsDetected() throws Exception {
        Cookie stolen = rememberMeCookie(formLogin("alice", "alice-password", null, true));
        // The owner's browser uses the cookie first: the token in the database moves on.
        mockMvc.perform(get("/api/me").cookie(stolen)).andExpect(authenticated());

        // The thief comes with the old token of the same series.
        assertThatThrownBy(() -> mockMvc.perform(get("/api/me").cookie(stolen)))
                .isInstanceOf(CookieTheftException.class);

        // Spring Security deleted every remembered browser of alice.
        assertThat(rememberMeRows("alice")).isZero();
    }

    @Test
    void aMadeUpCookieIsIgnored() throws Exception {
        mockMvc.perform(get("/api/me").cookie(new Cookie("remember-me", "bm90OmEtdG9rZW4")))
                .andExpect(unauthenticated());
    }
}
