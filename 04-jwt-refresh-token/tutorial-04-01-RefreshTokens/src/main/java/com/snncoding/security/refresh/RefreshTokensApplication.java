package com.snncoding.security.refresh;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Tutorial 04.01 - Refresh Tokens: module 04 of the series in one application.
 * <p>
 * The bookshop's API of module 03, with a token lifecycle: a login returns a short-lived access token (a JWT,
 * 15 minutes) and a long-lived refresh token (opaque, stored as a hash, 7 days). The client exchanges the refresh
 * token for a new pair before the access token runs out (04.01), the server stores and rotates the refresh
 * tokens (04.02, 04.03), sessions can be revoked and logged out (04.04, 04.05), and revoked access tokens are
 * refused through a denylist until they expire (04.06).
 * <p>
 * {@code @EnableScheduling}: the {@code TokenCleanupJob} deletes expired rows every hour.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class RefreshTokensApplication {

    public static void main(String[] args) {
        SpringApplication.run(RefreshTokensApplication.class, args);
    }
}
