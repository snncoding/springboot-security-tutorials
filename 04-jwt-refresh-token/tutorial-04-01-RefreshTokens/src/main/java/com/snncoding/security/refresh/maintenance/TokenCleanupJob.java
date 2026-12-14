package com.snncoding.security.refresh.maintenance;

import com.snncoding.security.refresh.denylist.AccessTokenDenylist;
import com.snncoding.security.refresh.session.RefreshTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 04.06 and 04.02: keeps the token tables small.
 * <ul>
 *   <li>Denylist rows of access tokens that expired on their own: the signature check refuses those anyway.</li>
 *   <li>Sessions that ended (expired or revoked) longer than {@code bookshop.refresh.retention} ago, with all
 *       their refresh tokens.</li>
 * </ul>
 * Every hour by default ({@code bookshop.refresh.cleanup-cron}). With several instances every instance runs it;
 * that is harmless here (two deletes of the same rows), Chapter 11 shows how to run it once.
 */
@Component
public class TokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(TokenCleanupJob.class);

    private final AccessTokenDenylist denylist;
    private final RefreshTokenService refreshTokens;

    public TokenCleanupJob(AccessTokenDenylist denylist, RefreshTokenService refreshTokens) {
        this.denylist = denylist;
        this.refreshTokens = refreshTokens;
    }

    @Scheduled(cron = "${bookshop.refresh.cleanup-cron}")
    public void cleanUp() {
        int denied = denylist.purgeExpired();
        int sessions = refreshTokens.purgeEnded();
        log.info("CLEANUP: denylist rows deleted={} sessions deleted={}", denied, sessions);
    }
}
