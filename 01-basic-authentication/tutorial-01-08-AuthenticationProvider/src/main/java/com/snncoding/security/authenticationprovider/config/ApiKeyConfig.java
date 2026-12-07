package com.snncoding.security.authenticationprovider.config;

import com.snncoding.security.authenticationprovider.apikey.ApiClient;
import com.snncoding.security.authenticationprovider.apikey.ApiKeyStore;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * New in 01.08: the API clients and their keys, stored as SHA-256 hashes.
 * <p>
 * The keys are printed below for the tutorial only. In production a key is shown once, when it is
 * created, and only its hash is kept (module 28).
 */
@Configuration
public class ApiKeyConfig {

    // bks_reports_5f1c9a7e2d4b8036
    static final String REPORTS_KEY_HASH = "e118901132b63e9e9bd972aafaa1bb37d3f2d8558a00c325da36abfcb2931cef";
    // bks_reports_2025a1b2c3d4e5f6, the script's old key, withdrawn
    static final String OLD_REPORTS_KEY_HASH = "b4506eb7fafc4729861b92085d82f8e5974009736d9f5433770d1af53d20408d";

    @Bean
    ApiKeyStore apiKeyStore() {
        return new ApiKeyStore(List.of(
                // The partner's nightly report script: the same role as the partner account.
                new ApiClient("partner-reports", REPORTS_KEY_HASH, List.of("PARTNER"), false),
                // Its previous key, revoked when the new one was issued.
                new ApiClient("partner-reports-2025", OLD_REPORTS_KEY_HASH, List.of("PARTNER"), true)));
    }
}
