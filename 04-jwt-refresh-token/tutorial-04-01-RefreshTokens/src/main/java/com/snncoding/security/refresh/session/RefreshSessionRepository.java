package com.snncoding.security.refresh.session;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** 04.02: the login sessions. */
public interface RefreshSessionRepository extends JpaRepository<RefreshSession, String> {

    /** 04.04: "where am I logged in?" Only sessions that are still active, newest first. */
    @Query("""
            select s from RefreshSession s
            where s.username = :username and s.revokedAt is null and s.expiresAt > :now
            order by s.createdAt desc""")
    List<RefreshSession> findActive(String username, Instant now);

    /** 04.05 logout everywhere, 04.04 admin revocation. */
    List<RefreshSession> findByUsernameAndRevokedAtIsNull(String username);

    /** The cleanup job: sessions that ended more than the retention ago. Their tokens go with them (cascade). */
    @Modifying
    @Query("delete from RefreshSession s where s.expiresAt < :before or s.revokedAt < :before")
    int deleteEndedBefore(Instant before);
}
