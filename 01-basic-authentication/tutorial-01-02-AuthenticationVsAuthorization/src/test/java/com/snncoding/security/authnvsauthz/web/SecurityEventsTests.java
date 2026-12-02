package com.snncoding.security.authnvsauthz.web;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;

import static com.snncoding.security.authnvsauthz.BasicAuth.alice;
import static com.snncoding.security.authnvsauthz.BasicAuth.basic;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves the ORDER of the two phases with the events Spring Security publishes:
 * first authentication succeeds or fails, then authorization grants or denies.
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
    void aliceOnAdminEndpointIsFirstAuthenticatedThenDenied(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isForbidden());

        // The two security events, in the order they were published
        assertThat(events.stream()
                .filter(e -> e instanceof AuthenticationSuccessEvent || e instanceof AuthorizationDeniedEvent)
                .map(e -> e.getClass().getSimpleName()))
                .containsExactly("AuthenticationSuccessEvent", "AuthorizationDeniedEvent");

        assertThat(events.stream(AuthenticationSuccessEvent.class))
                .singleElement()
                .satisfies(e -> assertThat(e.getAuthentication().getName()).isEqualTo("alice"));
        assertThat(events.stream(AuthorizationDeniedEvent.class))
                .singleElement()
                .satisfies(e -> assertThat(((HttpServletRequest) e.getSource()).getRequestURI())
                        .isEqualTo("/api/admin/report"));

        assertThat(output).contains("AUTHORIZATION denied: user=alice target=GET /api/admin/report");
    }

    @Test
    void wrongPasswordStopsAtAuthenticationAndNeverReachesAuthorization() throws Exception {
        mockMvc.perform(get("/api/admin/report").header(HttpHeaders.AUTHORIZATION, basic("alice", "wrong")))
                .andExpect(status().isUnauthorized());

        assertThat(events.stream(AuthenticationFailureBadCredentialsEvent.class)).hasSize(1);
        assertThat(events.stream(AuthorizationDeniedEvent.class)).isEmpty();
    }

    @Test
    void anonymousCallerIsDeniedByAuthorizationWithoutAnyAuthenticationAttempt(CapturedOutput output)
            throws Exception {
        mockMvc.perform(get("/api/admin/report"))
                .andExpect(status().isUnauthorized());

        assertThat(events.stream(AuthenticationSuccessEvent.class)).isEmpty();
        assertThat(events.stream(AuthorizationDeniedEvent.class)).hasSize(1);
        assertThat(output).contains("AUTHORIZATION denied: user=anonymousUser target=GET /api/admin/report");
    }
}
