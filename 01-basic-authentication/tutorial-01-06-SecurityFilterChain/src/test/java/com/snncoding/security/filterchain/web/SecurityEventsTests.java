package com.snncoding.security.filterchain.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationFailureDisabledEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import static com.snncoding.security.filterchain.BasicAuth.basic;
import static com.snncoding.security.filterchain.BasicAuth.bob;
import static com.snncoding.security.filterchain.BasicAuth.carol;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The events tell WHY a login failed, although every failure looks the same from outside (401).
 */
@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@ExtendWith(OutputCaptureExtension.class)
class SecurityEventsTests {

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
}
