package com.snncoding.security.refresh.revocation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 04.04 Revocation: a session can end before its time, by the user, by an administrator, or because the account
 * changed.
 */
class RevocationTests extends ApiTestSupport {

    @Autowired
    private JdbcTemplate jdbc;

    private static String sid(Tokens tokens) {
        return (String) claimOf(tokens.access(), "sid");
    }

    @Test
    void theUserSeesEveryActiveSessionAndWhichOneIsThisOne() throws Exception {
        Tokens phone = loginFrom("dave", "BookshopApp/2.1 (Android 15)");
        Tokens laptop = loginFrom("dave", "Mozilla/5.0 (Windows NT 10.0)");

        mockMvc.perform(get("/api/me/sessions").with(bearer(laptop.access())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].current".formatted(sid(laptop))).value(true))
                .andExpect(jsonPath("$[?(@.id == '%s')].current".formatted(sid(phone))).value(false))
                .andExpect(jsonPath("$[?(@.id == '%s')].client".formatted(sid(phone)))
                        .value("BookshopApp/2.1 (Android 15)"));
    }

    @Test
    void endingOneSessionStopsItsRefreshTokenAndItsAccessToken() throws Exception {
        Tokens phone = loginPair("alice", "alice-password");
        Tokens laptop = loginPair("alice", "alice-password");

        mockMvc.perform(delete("/api/me/sessions/" + sid(phone)).with(bearer(laptop.access())))
                .andExpect(status().isNoContent());

        assertThat(refresh(phone.refresh()).getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(get("/api/me").with(bearer(phone.access())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token was revoked"));
        // The laptop is untouched.
        mockMvc.perform(get("/api/me").with(bearer(laptop.access()))).andExpect(status().isOk());
        assertThat(refresh(laptop.refresh()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void aRevokedSessionIsNoLongerListed() throws Exception {
        Tokens phone = loginPair("erin", "bücher:2026");
        Tokens laptop = loginPair("erin", "bücher:2026");

        mockMvc.perform(delete("/api/me/sessions/" + sid(phone)).with(bearer(laptop.access())));

        mockMvc.perform(get("/api/me/sessions").with(bearer(laptop.access())))
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(sid(phone))).isEmpty());
    }

    @Test
    void nobodyCanEndTheSessionOfSomebodyElse() throws Exception {
        Tokens alice = loginPair("alice", "alice-password");
        Tokens erin = loginPair("erin", "bücher:2026");

        mockMvc.perform(delete("/api/me/sessions/" + sid(alice)).with(bearer(erin.access())))
                .andExpect(status().isNotFound());
        assertThat(refresh(alice.refresh()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void anAdministratorEndsEverySessionOfAUser() throws Exception {
        Tokens phone = loginPair("alice", "alice-password");
        Tokens laptop = loginPair("alice", "alice-password");
        String bob = tokenFor("bob", "bob-password");

        mockMvc.perform(post("/api/admin/users/alice/revoke-sessions").with(bearer(bob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));

        assertThat(refresh(phone.refresh()).getResponse().getStatus()).isEqualTo(400);
        assertThat(refresh(laptop.refresh()).getResponse().getStatus()).isEqualTo(400);
        mockMvc.perform(get("/api/me").with(bearer(laptop.access()))).andExpect(status().isUnauthorized());
        // A new login works: revocation ends sessions, it does not lock the account.
        assertThat(loginPair("alice", "alice-password").refresh()).isNotBlank();
    }

    @Test
    void onlyAnAdministratorMayEndTheSessionsOfOthers() throws Exception {
        String alice = tokenFor("alice", "alice-password");

        mockMvc.perform(post("/api/admin/users/erin/revoke-sessions").with(bearer(alice)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aDisabledAccountCannotRefresh() throws Exception {
        Tokens tokens = loginPair("erin", "bücher:2026");
        jdbc.update("update app_user set enabled = false where username = 'erin'");
        try {
            assertThat(refresh(tokens.refresh()).getResponse().getStatus()).isEqualTo(400);

            String reason = jdbc.queryForObject("select revoke_reason from refresh_session where id = ?",
                    String.class, sid(tokens));
            assertThat(reason).isEqualTo("ACCOUNT_DISABLED");
            // The access token of the session is denied at once.
            mockMvc.perform(get("/api/me").with(bearer(tokens.access()))).andExpect(status().isUnauthorized());
        }
        finally {
            jdbc.update("update app_user set enabled = true where username = 'erin'");
        }
    }

    @Test
    void aLockedAccountCannotRefreshEither() throws Exception {
        Tokens tokens = loginPair("erin", "bücher:2026");
        jdbc.update("update app_user set account_locked = true where username = 'erin'");
        try {
            assertThat(refresh(tokens.refresh()).getResponse().getStatus()).isEqualTo(400);
        }
        finally {
            jdbc.update("update app_user set account_locked = false where username = 'erin'");
        }
    }

    @Test
    void aNewRoleArrivesWithTheNextRefresh() throws Exception {
        Tokens tokens = loginPair("erin", "bücher:2026");
        mockMvc.perform(get("/api/support/tickets").with(bearer(tokens.access()))).andExpect(status().isForbidden());

        jdbc.update("insert into app_user_authority (user_id, authority) values (5, 'ROLE_SUPPORT')");
        try {
            Tokens refreshed = refreshPair(tokens.refresh());
            mockMvc.perform(get("/api/support/tickets").with(bearer(refreshed.access())))
                    .andExpect(status().isOk());
        }
        finally {
            jdbc.update("delete from app_user_authority where user_id = 5 and authority = 'ROLE_SUPPORT'");
        }
    }
}
