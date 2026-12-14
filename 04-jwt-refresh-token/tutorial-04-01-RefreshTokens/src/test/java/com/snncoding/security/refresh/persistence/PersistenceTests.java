package com.snncoding.security.refresh.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.session.OpaqueTokens;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 04.02 Persistence: the server remembers every refresh token, as a hash, inside a session.
 */
class PersistenceTests extends ApiTestSupport {

    @Autowired
    private JdbcTemplate jdbc;

    private Map<String, Object> tokenRow(String refreshToken) {
        return jdbc.queryForMap("select * from refresh_token where token_hash = ?", OpaqueTokens.hash(refreshToken));
    }

    @Test
    void onlyTheHashOfTheRefreshTokenIsStored() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        Map<String, Object> row = tokenRow(tokens.refresh());

        assertThat(row.get("TOKEN_HASH")).asString().hasSize(64).matches("[0-9a-f]+");
        // The token itself is in no column of any row.
        List<Map<String, Object>> all = jdbc.queryForList("select * from refresh_token");
        assertThat(all).allSatisfy(r -> assertThat(r.values()).doesNotContain(tokens.refresh()));
    }

    @Test
    void theHashIsSha256() {
        assertThat(OpaqueTokens.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void theAccessTokenCarriesTheSessionIdAsSid() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        Map<String, Object> row = tokenRow(tokens.refresh());

        assertThat(claimOf(tokens.access(), "sid")).isEqualTo(row.get("SESSION_ID"));
        mockMvc.perform(get("/api/me").with(bearer(tokens.access())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(row.get("SESSION_ID")));
    }

    @Test
    void theTokenRowRemembersItsAccessToken() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        Map<String, Object> row = tokenRow(tokens.refresh());

        assertThat(row.get("ACCESS_TOKEN_JTI")).isEqualTo(claimOf(tokens.access(), "jti"));
        assertThat(row.get("USED_AT")).isNull();
    }

    @Test
    void theSessionRowKnowsTheUserTheDeviceAndItsEnd() throws Exception {
        Tokens tokens = loginFrom("erin", "BookshopApp/2.1 (Android 15)");
        String sid = (String) claimOf(tokens.access(), "sid");

        Map<String, Object> session = jdbc.queryForMap("select * from refresh_session where id = ?", sid);

        assertThat(session.get("USERNAME")).isEqualTo("erin");
        assertThat(session.get("CLIENT")).isEqualTo("BookshopApp/2.1 (Android 15)");
        assertThat(session.get("REVOKED_AT")).isNull();
        Duration lifetime = Duration.between(((Timestamp) session.get("CREATED_AT")).toInstant(),
                ((Timestamp) session.get("EXPIRES_AT")).toInstant());
        assertThat(lifetime).isEqualTo(Duration.ofDays(30));
    }

    @Test
    void everyLoginStartsItsOwnSession() throws Exception {
        Tokens phone = loginPair("alice", "alice-password");
        Tokens laptop = loginPair("alice", "alice-password");

        assertThat(claimOf(phone.access(), "sid")).isNotEqualTo(claimOf(laptop.access(), "sid"));
    }

    @Test
    void aTokenTheServerNeverIssuedIsUnknown() throws Exception {
        String guess = OpaqueTokens.generate();

        assertThat(refresh(guess).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void aStolenHashIsUseless() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        String hash = (String) tokenRow(tokens.refresh()).get("TOKEN_HASH");

        // Somebody copied the table and sends the hash as if it were the token: it is hashed again, no match.
        assertThat(refresh(hash).getResponse().getStatus()).isEqualTo(400);
    }
}
