package com.snncoding.security.refresh.session;

/**
 * A refresh token was refused. The {@link Reason} goes to the log; the client always gets the same answer
 * ({@code 400 invalid_grant}, RFC 6749 section 5.2): whatever the reason, the only way forward is to log in.
 */
public class InvalidRefreshTokenException extends RuntimeException {

    public enum Reason {
        /** No row with this hash: never issued by us, mistyped, or deleted by the cleanup job. */
        UNKNOWN,
        /** The token's 7 days are over. */
        EXPIRED,
        /** The session reached its 30 days. */
        SESSION_EXPIRED,
        /** The session was revoked: logout, revocation, an earlier reuse. */
        REVOKED,
        /** 04.03: the token was already exchanged. The whole session is revoked right now. */
        REUSED,
        /** 04.04: the account is disabled or locked now. */
        ACCOUNT_DISABLED
    }

    private final Reason reason;

    public InvalidRefreshTokenException(Reason reason, String detail) {
        super(detail);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
