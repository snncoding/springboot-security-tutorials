package com.snncoding.security.refresh.token;

import org.springframework.security.core.AuthenticationException;

/**
 * 03.09 Error Handling: an access token was sent, and it was refused.
 * <p>
 * An {@link AuthenticationException}, so the {@code AuthenticationEntryPoint} can answer it like every other
 * "who are you?" problem. The {@link Reason} decides what the client is told; the message (the detail from the
 * decoder) only goes to the log.
 */
public class InvalidAccessTokenException extends AuthenticationException {

    /** What the client may learn. Three answers: "refresh", "log in again" or "your token is broken". */
    public enum Reason {
        /** exp is in the past (beyond the clock skew). The client should get a new token. */
        EXPIRED("The access token expired"),
        /**
         * 04.06: the token is genuine and not expired, but it was revoked (logout, revocation, reuse detection)
         * and is on the denylist. Like EXPIRED: the client should get a new token, by logging in again.
         */
        REVOKED("The access token was revoked"),
        /** Anything else: malformed, wrong signature, wrong algorithm, wrong issuer or audience, missing claims. */
        INVALID("The access token is invalid");

        private final String description;

        Reason(String description) {
            this.description = description;
        }

        /** The text for the {@code error_description} of the WWW-Authenticate header and the problem body. */
        public String description() {
            return description;
        }
    }

    private final Reason reason;

    public InvalidAccessTokenException(Reason reason, String detail, Throwable cause) {
        super(detail, cause);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
