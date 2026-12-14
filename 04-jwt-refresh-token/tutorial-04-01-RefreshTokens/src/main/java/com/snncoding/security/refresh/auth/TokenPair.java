package com.snncoding.security.refresh.auth;

import com.snncoding.security.refresh.session.IssuedRefreshToken;
import com.snncoding.security.refresh.token.AccessToken;

/**
 * 04.01: what a login and a refresh return: a short-lived access token for the API, and a long-lived refresh
 * token for the next refresh.
 */
public record TokenPair(AccessToken accessToken, IssuedRefreshToken refreshToken) {
}
