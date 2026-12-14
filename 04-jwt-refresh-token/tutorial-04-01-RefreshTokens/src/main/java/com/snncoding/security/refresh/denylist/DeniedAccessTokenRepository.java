package com.snncoding.security.refresh.denylist;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** 04.06: the denylist table. */
public interface DeniedAccessTokenRepository extends JpaRepository<DeniedAccessToken, String> {

    /** The cleanup job: rows of tokens that expired on their own. */
    @Modifying
    @Query("delete from DeniedAccessToken d where d.expiresAt < :now")
    int deleteExpired(Instant now);
}
