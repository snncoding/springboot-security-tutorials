package com.snncoding.security.refresh.session;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The refresh token settings ({@code bookshop.refresh.*} in application.properties).
 *
 * @param tokenValidity      04.01: how long ONE refresh token works after it was issued (7 days). Every
 *                           refresh issues a new one (04.03), so an app that is used every week stays logged in.
 * @param sessionMaxLifetime 04.03: the absolute end of a login session (30 days). Rotation never extends it:
 *                           after 30 days the user types the password again, however active they were.
 * @param retention          how long revoked and expired sessions stay in the database before the cleanup job
 *                           deletes them. They are kept for a while so that "where am I logged in?" and the
 *                           logs can still explain what happened.
 */
@ConfigurationProperties("bookshop.refresh")
public record RefreshProperties(Duration tokenValidity, Duration sessionMaxLifetime, Duration retention) {
}
