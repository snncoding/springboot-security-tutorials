package com.snncoding.security.refresh.session;

/**
 * Why a login session ended before its time. Stored in {@code refresh_session.revoke_reason} and in the
 * denylist, and written to the log. The client is never told the reason of a refused refresh (04.04).
 */
public enum RevocationReason {
    /** 04.05: the user logged out on this device. */
    LOGOUT,
    /** 04.05: the user logged out everywhere. */
    LOGOUT_ALL,
    /** 04.04: the user ended one of their sessions from another device ("this is not my phone"). */
    USER_REVOKED,
    /** 04.04: an administrator ended every session of the user. */
    ADMIN_REVOKED,
    /** 04.03: a refresh token was used a second time. Somebody has a copy: the whole session is ended. */
    REUSE_DETECTED,
    /** 04.04: the account was disabled or locked; noticed at the next refresh. */
    ACCOUNT_DISABLED
}
