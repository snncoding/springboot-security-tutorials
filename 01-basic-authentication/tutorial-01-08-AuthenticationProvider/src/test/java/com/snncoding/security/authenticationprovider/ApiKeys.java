package com.snncoding.security.authenticationprovider;

/**
 * The API keys of the tutorial (new in 01.08), sent in the X-API-Key header.
 */
public final class ApiKeys {

    private ApiKeys() {
    }

    /** The header name. */
    public static final String HEADER = "X-API-Key";

    /** The partner's report script: client partner-reports, ROLE_PARTNER. */
    public static final String REPORTS = "bks_reports_5f1c9a7e2d4b8036";

    /** The script's previous key: known, but revoked. */
    public static final String REVOKED = "bks_reports_2025a1b2c3d4e5f6";

    /** Our format, but no client has this key. */
    public static final String UNKNOWN = "bks_reports_000000000000dead";

    /** Not our format at all: our provider abstains. */
    public static final String FOREIGN = "sk_live_9a8b7c6d5e4f3a2b";
}
