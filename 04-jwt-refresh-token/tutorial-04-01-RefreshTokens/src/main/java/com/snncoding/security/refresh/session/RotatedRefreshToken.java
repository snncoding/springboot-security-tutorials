package com.snncoding.security.refresh.session;

/**
 * 04.03: the result of a successful exchange: whose session it is. The new refresh token is issued once the new
 * access token exists, because the refresh token row remembers the access token's id (04.06).
 *
 * @param session the session the old token belonged to; the new token joins it
 */
public record RotatedRefreshToken(RefreshSession session) {
}
