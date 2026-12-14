package com.snncoding.security.refresh.rotation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.session.OpaqueTokens;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 04.03 Rotation: every refresh token works once. A second use is a stolen copy, and ends the whole session.
 */
class RotationTests extends ApiTestSupport {

    private static final String REVOKED = "Bearer realm=\"bookshop\", error=\"invalid_token\", "
            + "error_description=\"The access token was revoked\"";

    @Autowired
    private JdbcTemplate jdbc;

    private String revokeReasonOf(String accessToken) {
        return jdbc.queryForObject("select revoke_reason from refresh_session where id = ?", String.class,
                claimOf(accessToken, "sid"));
    }

    @Test
    void everyRefreshReturnsANewRefreshTokenAndUsesUpTheOldOne() throws Exception {
        Tokens first = loginPair("alice", "alice-password");

        Tokens second = refreshPair(first.refresh());

        assertThat(second.refresh()).isNotEqualTo(first.refresh());
        Object usedAt = jdbc.queryForObject("select used_at from refresh_token where token_hash = ?", Object.class,
                OpaqueTokens.hash(first.refresh()));
        assertThat(usedAt).isNotNull();
        assertThat(claimOf(second.access(), "sid")).isEqualTo(claimOf(first.access(), "sid"));
    }

    @Test
    void theNewRefreshTokenWorksAgainAndAgain() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        for (int i = 0; i < 5; i++) {
            clock.advance(Duration.ofMinutes(15));
            tokens = refreshPair(tokens.refresh());
        }
        mockMvc.perform(get("/api/orders").with(bearer(tokens.access()))).andExpect(status().isOk());
    }

    @Test
    void aUsedRefreshTokenIsRefused() throws Exception {
        Tokens first = loginPair("alice", "alice-password");
        refreshPair(first.refresh());

        assertThat(refresh(first.refresh()).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void reuseEndsTheWholeSessionForTheThiefAndTheUser() throws Exception {
        Tokens stolen = loginPair("alice", "alice-password");
        // The thief uses the copy first ...
        Tokens thief = refreshPair(stolen.refresh());
        // ... then Alice's app uses the original: reuse detected.
        assertThat(refresh(stolen.refresh()).getResponse().getStatus()).isEqualTo(400);

        // The thief's new refresh token is dead too ...
        assertThat(refresh(thief.refresh()).getResponse().getStatus()).isEqualTo(400);
        // ... and so is the thief's access token, through the denylist (04.06).
        mockMvc.perform(get("/api/me").with(bearer(thief.access())))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", REVOKED));
        assertThat(revokeReasonOf(thief.access())).isEqualTo("REUSE_DETECTED");
    }

    @Test
    void reuseEndsOnlyThatSession() throws Exception {
        Tokens phone = loginPair("alice", "alice-password");
        Tokens laptop = loginPair("alice", "alice-password");
        refreshPair(phone.refresh());
        refresh(phone.refresh()); // reuse on the phone session

        assertThat(refresh(laptop.refresh()).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void rotationNeverExtendsTheSessionBeyondThirtyDays() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        for (int day = 6; day < 30; day += 6) {
            clock.advance(Duration.ofDays(6));
            tokens = refreshPair(tokens.refresh());
        }
        // Day 24: the new refresh token lives 6 days, the rest of the session, not 7.
        clock.advance(Duration.ofDays(5));
        String json = refresh(tokens.refresh()).getResponse().getContentAsString(); // day 29
        long expiresIn = ((Number) JsonPath.read(json, "$.refresh_token_expires_in")).longValue();
        assertThat(Duration.ofSeconds(expiresIn)).isEqualTo(Duration.ofDays(1));

        clock.advance(Duration.ofDays(1).plusSeconds(1)); // day 30
        String last = JsonPath.read(json, "$.refresh_token");
        assertThat(refresh(last).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void twoRefreshesWithTheSameTokenAtTheSameMomentCannotBothWin() throws Exception {
        Tokens tokens = loginPair("alice", "alice-password");
        int parallel = 4;
        ExecutorService pool = Executors.newFixedThreadPool(parallel);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < parallel; i++) {
                Callable<Integer> call = () -> {
                    start.await();
                    return refresh(tokens.refresh()).getResponse().getStatus();
                };
                results.add(pool.submit(call));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).filteredOn(s -> s == 200).hasSizeLessThanOrEqualTo(1);
            assertThat(statuses).filteredOn(s -> s == 400).hasSizeGreaterThanOrEqualTo(parallel - 1);
        }
        finally {
            pool.shutdownNow();
        }
    }
}
