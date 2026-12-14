package com.snncoding.security.refresh.session;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** 04.02: the refresh tokens, found by their hash. */
public interface StoredRefreshTokenRepository extends JpaRepository<StoredRefreshToken, Long> {

    /** The only way to find a token: hash what the client sent, look the hash up. */
    @Query("select t from StoredRefreshToken t join fetch t.session where t.tokenHash = :tokenHash")
    Optional<StoredRefreshToken> findByTokenHash(String tokenHash);

    /**
     * 04.03: marks a token as used, but only if nobody did it before. One SQL statement, so two requests with
     * the same token at the same moment cannot both succeed: the database lets exactly one of them change the
     * row. Returns 1 for the winner, 0 for the other one.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update StoredRefreshToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
    int markUsed(Long id, Instant now);

    /** 04.06: the access tokens of a session that are still valid, to put on the denylist. */
    @Query("select t from StoredRefreshToken t where t.session.id = :sessionId and t.accessTokenExpiresAt > :now")
    List<StoredRefreshToken> findWithLiveAccessToken(String sessionId, Instant now);

    long countBySessionId(String sessionId);
}
