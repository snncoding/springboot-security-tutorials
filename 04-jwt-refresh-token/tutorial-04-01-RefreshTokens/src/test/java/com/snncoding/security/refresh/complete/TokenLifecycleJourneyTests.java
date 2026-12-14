package com.snncoding.security.refresh.complete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * 04.07 Complete App: the story of Chapter 1 from start to end, every step of module 04 in one journey.
 */
class TokenLifecycleJourneyTests extends ApiTestSupport {

    @Test
    void alicesWeek() throws Exception {
        // Monday: Alice logs in on her phone and on her laptop (04.01, 04.02).
        Tokens phone = loginFrom("alice", "BookshopApp/2.1 (Android 15)");
        Tokens laptop = loginFrom("alice", "Mozilla/5.0 (Windows NT 10.0)");
        mockMvc.perform(post("/api/orders").with(bearer(phone.access())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"978-0-13-468599-1\",\"quantity\":1}"))
                .andExpect(status().isCreated());

        // 20 minutes later the phone's access token has expired. The app refreshes silently (04.01, 04.03).
        clock.advance(Duration.ofMinutes(20));
        mockMvc.perform(get("/api/orders").with(bearer(phone.access()))).andExpect(status().isUnauthorized());
        Tokens phone2 = refreshPair(phone.refresh());
        mockMvc.perform(get("/api/orders").with(bearer(phone2.access())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].isbn").value(org.hamcrest.Matchers.hasItem("978-0-13-468599-1")));

        // Tuesday: malware copied the phone's newest refresh token and uses it first.
        clock.advance(Duration.ofDays(1));
        Tokens thief = refreshPair(phone2.refresh());
        // The phone refreshes with its copy: reuse detected, the phone session ends for both (04.03).
        assertThat(refresh(phone2.refresh()).getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(get("/api/orders").with(bearer(thief.access())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token was revoked")); // 04.06

        // The laptop never noticed anything.
        Tokens laptop2 = refreshPair(laptop.refresh());

        // Alice logs in on the phone again, then looks at her sessions from the laptop (04.04).
        Tokens phone3 = loginFrom("alice", "BookshopApp/2.1 (Android 15)");
        mockMvc.perform(get("/api/me/sessions").with(bearer(laptop2.access())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));

        // She ends the phone session from the laptop: lost phone (04.04).
        String phoneSid = (String) claimOf(phone3.access(), "sid");
        mockMvc.perform(delete("/api/me/sessions/" + phoneSid).with(bearer(laptop2.access())))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/me").with(bearer(phone3.access()))).andExpect(status().isUnauthorized());

        // Friday: she logs out on the laptop (04.05). Nothing of the week works any more.
        mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(laptop2.refresh()))).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/me").with(bearer(laptop2.access()))).andExpect(status().isUnauthorized());
        for (String refreshToken : new String[] {phone.refresh(), phone2.refresh(), thief.refresh(),
                laptop.refresh(), laptop2.refresh(), phone3.refresh()}) {
            assertThat(refresh(refreshToken).getResponse().getStatus()).isEqualTo(400);
        }
    }

    @Test
    void anAdministratorStopsAStolenAccount() throws Exception {
        Tokens erin = loginPair("erin", "bücher:2026");
        String bob = tokenFor("bob", "bob-password");

        mockMvc.perform(post("/api/admin/users/erin/revoke-sessions").with(bearer(bob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revokedSessions").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/orders").with(bearer(erin.access()))).andExpect(status().isUnauthorized());
        assertThat(refresh(erin.refresh()).getResponse().getStatus()).isEqualTo(400);
    }
}
