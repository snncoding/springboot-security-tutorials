package com.snncoding.security.authenticationprovider.web;

import com.snncoding.security.authenticationprovider.ApiKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationFailureDisabledEvent;
import org.springframework.security.authentication.event.AuthenticationFailureLockedEvent;
import org.springframework.security.authentication.event.AuthenticationFailureProviderNotFoundEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.snncoding.security.authenticationprovider.BasicAuth.basic;
import static com.snncoding.security.authenticationprovider.BasicAuth.bob;
import static com.snncoding.security.authenticationprovider.BasicAuth.carol;
import static com.snncoding.security.authenticationprovider.BasicAuth.frank;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The events tell WHY a login failed, although every failure looks the same from outside (401).
 */
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@ExtendWith(OutputCaptureExtension.class)
class SecurityEventsTests {

    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationEvents events;

    @Test
    void bobIsAuthenticatedAndNotDenied() throws Exception {
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk());

        assertThat(events.stream(AuthenticationSuccessEvent.class)).hasSize(1);
        assertThat(events.stream(AuthorizationDeniedEvent.class)).isEmpty();
    }

    @Test
    void disabledCarolFailsWithADisabledEvent(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, carol()))
                .andExpect(status().isUnauthorized());

        assertThat(events.stream(AuthenticationFailureDisabledEvent.class)).hasSize(1);
        assertThat(events.stream(AuthorizationDeniedEvent.class)).isEmpty();
        assertThat(output).contains("AUTHENTICATION failure: user=carol reason=DisabledException");
    }

    @Test
    void theAccountFlagsAreCheckedBeforeThePassword() throws Exception {
        // A WRONG password for carol still produces a DisabledException, not BadCredentialsException:
        // DaoAuthenticationProvider checks the account flags first, then the password.
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("carol", "wrong")))
                .andExpect(status().isUnauthorized());

        assertThat(events.stream(AuthenticationFailureDisabledEvent.class)).hasSize(1);
        assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).isEmpty();
    }

    @Test
    void anUnknownUserLooksLikeAWrongPassword(CapturedOutput output) throws Exception {
        // UsernameNotFoundException is hidden behind BadCredentialsException, so the event (and any
        // response) does not reveal whether the user name exists.
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("mallory", "secret")))
                .andExpect(status().isUnauthorized());

        assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).hasSize(1);
        assertThat(output).contains("AUTHENTICATION failure: user=mallory reason=BadCredentialsException");
    }

    @Test
    void everyRequestIsAFullLogin() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, bob())).andExpect(status().isOk());
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, bob())).andExpect(status().isOk());

        // Two requests, two authentications: HTTP Basic remembers nothing between requests.
        assertThat(events.stream(AuthenticationSuccessEvent.class)).hasSize(2);
    }

    @Test
    void aMalformedHeaderFailsBeforeAnyLoginAttempt() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, "Basic !!!"))
                .andExpect(status().isUnauthorized());

        // The header could not even be decoded, so the AuthenticationManager was never called.
        assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).isEmpty();
        assertThat(events.stream(AuthenticationSuccessEvent.class)).isEmpty();
    }

    // ---- Since 01.07: one manager, one publisher, whoever calls it --------------------------

    @Test
    void lockedFrankFailsWithALockedEventThroughHttpBasic() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, frank()))
                .andExpect(status().isUnauthorized());

        assertThat(events.stream(AuthenticationFailureLockedEvent.class)).hasSize(1);
    }

    @Test
    void theLoginEndpointPublishesTheSameEvents() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"frank\",\"password\":\"frank-password\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"bob\",\"password\":\"bob-password\"}"))
                .andExpect(status().isOk());

        assertThat(events.stream(AuthenticationFailureLockedEvent.class)).hasSize(1);
        assertThat(events.stream(AuthenticationSuccessEvent.class)).hasSize(1);
    }

    @Test
    void thePartnerOnTheLoginPageIsABadCredentialsFailure(CapturedOutput output) throws Exception {
        // The web chain's manager does not know technical accounts: UsernameNotFoundException,
        // hidden as BadCredentialsException, published by the web chain's own manager.
        MvcResult loginPage = mockMvc.perform(get("/login")).andReturn();
        MockHttpSession session = (MockHttpSession) loginPage.getRequest().getSession(false);
        Matcher token = CSRF.matcher(loginPage.getResponse().getContentAsString());
        assertThat(token.find()).isTrue();

        mockMvc.perform(post("/login").session(session)
                        .param("username", "partner").param("password", "partner-password")
                        .param("_csrf", token.group(1)))
                .andExpect(status().isFound());

        assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).hasSize(1);
        assertThat(output).contains("AUTHENTICATION failure: user=partner reason=BadCredentialsException");
    }

    // ---- New in 01.08: the API key provider publishes through the same manager ----------------

    @Test
    void aValidKeyIsAnAuthenticationSuccessForTheClient(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/api/partner/report").header(ApiKeys.HEADER, ApiKeys.REPORTS))
                .andExpect(status().isOk());

        assertThat(events.stream(AuthenticationSuccessEvent.class)).hasSize(1);
        assertThat(output).contains("AUTHENTICATION success: user=partner-reports authorities=[ROLE_PARTNER]");
    }

    @Test
    void eachRejectedKeyHasItsOwnReason(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/api/hello").header(ApiKeys.HEADER, ApiKeys.UNKNOWN)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/hello").header(ApiKeys.HEADER, ApiKeys.REVOKED)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/hello").header(ApiKeys.HEADER, ApiKeys.FOREIGN)).andExpect(status().isUnauthorized());

        assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).hasSize(1);
        assertThat(events.stream(AuthenticationFailureDisabledEvent.class)).hasSize(1);
        assertThat(events.stream(AuthenticationFailureProviderNotFoundEvent.class)).hasSize(1);
        assertThat(output).contains("AUTHENTICATION failure: user=bks_...dead reason=BadCredentialsException");
        assertThat(output).contains("AUTHENTICATION failure: user=bks_...e5f6 reason=DisabledException");
        assertThat(output).contains("AUTHENTICATION failure: user=sk_l...3a2b reason=ProviderNotFoundException");
    }

    @Test
    void theKeyItselfNeverReachesTheLog(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/api/hello").header(ApiKeys.HEADER, ApiKeys.REPORTS)).andExpect(status().isOk());
        mockMvc.perform(get("/api/hello").header(ApiKeys.HEADER, ApiKeys.REVOKED)).andExpect(status().isUnauthorized());

        assertThat(output).doesNotContain(ApiKeys.REPORTS).doesNotContain(ApiKeys.REVOKED);
    }
}
