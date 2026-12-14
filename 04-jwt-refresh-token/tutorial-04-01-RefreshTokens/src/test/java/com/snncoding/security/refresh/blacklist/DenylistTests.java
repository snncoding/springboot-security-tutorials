package com.snncoding.security.refresh.blacklist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.TestTokens;
import com.snncoding.security.refresh.maintenance.TokenCleanupJob;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 04.06 Blacklist: a revoked access token is refused until it would have expired anyway, then forgotten.
 */
class DenylistTests extends ApiTestSupport {

    private static final String REVOKED = "Bearer realm=\"bookshop\", error=\"invalid_token\", "
            + "error_description=\"The access token was revoked\"";

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TokenCleanupJob cleanup;

    private void logout(String refreshToken) throws Exception {
        mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refreshToken))).andExpect(status().isNoContent());
    }

    private Integer denylistRows(String jti) {
        return jdbc.queryForObject("select count(*) from access_token_denylist where jti = ?", Integer.class, jti);
    }

    @Test
    void aRevokedAccessTokenGetsItsOwnErrorDescription() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        logout(tokens.refresh());

        mockMvc.perform(get("/api/orders").with(bearer(tokens.access())))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", REVOKED))
                .andExpect(jsonPath("$.detail").value("The access token was revoked"));
    }

    @Test
    void theDenylistStoresTheJtiUntilTheTokensOwnExpiry() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        String jti = (String) claimOf(tokens.access(), "jti");
        long exp = ((Number) claimOf(tokens.access(), "exp")).longValue();

        logout(tokens.refresh());

        Timestamp expiresAt = jdbc.queryForObject(
                "select expires_at from access_token_denylist where jti = ?", Timestamp.class, jti);
        assertThat(expiresAt.toInstant()).isEqualTo(Instant.ofEpochSecond(exp));
        String reason = jdbc.queryForObject("select reason from access_token_denylist where jti = ?",
                String.class, jti);
        assertThat(reason).isEqualTo("LOGOUT");
    }

    @Test
    void theAccessTokensOfEarlierRefreshesAreDeniedToo() throws Exception {
        Tokens first = loginPair("alice", "alice-password");
        Tokens second = refreshPair(first.refresh());

        logout(second.refresh());

        mockMvc.perform(get("/api/me").with(bearer(first.access()))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/me").with(bearer(second.access()))).andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredAccessTokenIsNotListed() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        clock.advance(Duration.ofMinutes(20));

        logout(tokens.refresh());

        assertThat(denylistRows((String) claimOf(tokens.access(), "jti"))).isZero();
    }

    @Test
    void theCleanupJobForgetsTokensThatExpiredOnTheirOwn() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        String jti = (String) claimOf(tokens.access(), "jti");
        logout(tokens.refresh());
        assertThat(denylistRows(jti)).isOne();

        clock.advance(Duration.ofMinutes(16));
        cleanup.cleanUp();

        assertThat(denylistRows(jti)).isZero();
        // Still refused: now because it expired (03.08), no row needed.
        mockMvc.perform(get("/api/me").with(bearer(tokens.access())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token expired"));
    }

    @Test
    void theCleanupJobDeletesSessionsThatEndedLongAgo() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        String sid = (String) claimOf(tokens.access(), "sid");
        logout(tokens.refresh());

        clock.advance(Duration.ofDays(6));
        cleanup.cleanUp();
        assertThat(jdbc.queryForObject("select count(*) from refresh_session where id = ?", Integer.class, sid))
                .isOne();

        clock.advance(Duration.ofDays(2)); // retention 7 days
        cleanup.cleanUp();
        assertThat(jdbc.queryForObject("select count(*) from refresh_session where id = ?", Integer.class, sid))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from refresh_token where session_id = ?", Integer.class,
                sid)).isZero();
    }

    @Test
    void aTokenWithoutJtiCannotBeRevokedSoItIsRefused() throws Exception {
        String noJti = TestTokens.hs256(TestTokens.TEST_SECRET,
                TestTokens.claims("alice", List.of("USER"), clock.instant(), b -> b.jwtID(null)));

        mockMvc.perform(get("/api/me").with(bearer(noJti)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("The access token is invalid"));
    }

    @Test
    void aTokenThatIsNotRevokedCostsNoMoreThanBefore() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");

        mockMvc.perform(get("/api/me").with(bearer(tokens.access()))).andExpect(status().isOk());
        assertThat(denylistRows((String) claimOf(tokens.access(), "jti"))).isZero();
    }
}
