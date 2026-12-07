package com.snncoding.security.authenticationprovider.apikey;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;

import static com.snncoding.security.authenticationprovider.ApiKeys.FOREIGN;
import static com.snncoding.security.authenticationprovider.ApiKeys.REVOKED;
import static com.snncoding.security.authenticationprovider.ApiKeys.UNKNOWN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * How a ProviderManager combines its providers, shown with our provider and a second, recording one.
 * <p>
 * The rules: providers are asked in list order; a provider whose supports(...) says no is skipped; null means
 * "ask the next one"; a BadCredentialsException is remembered and the next one is asked; an account status
 * exception (disabled, locked, ...) stops the search at once.
 */
class ProviderChainTests {

    private final ApiKeyStore store = new ApiKeyStore(List.of(
            new ApiClient("partner-reports-2025", ApiKeyStore.sha256(REVOKED), List.of("PARTNER"), true)));

    private final ApiKeyAuthenticationProvider ours = new ApiKeyAuthenticationProvider(store);

    /** A second key provider that accepts every key and records that it was asked. */
    private final RecordingProvider other = new RecordingProvider();

    @Test
    void nullMeansTheNextProviderDecides() {
        ProviderManager manager = new ProviderManager(ours, other);

        Authentication result = manager.authenticate(ApiKeyAuthenticationToken.unauthenticated(FOREIGN));

        assertThat(other.asked).hasSize(1);
        assertThat(result.getName()).isEqualTo("other-system-client");
    }

    @Test
    void nullFromEveryProviderIsProviderNotFound() {
        ProviderManager manager = new ProviderManager(ours);

        assertThatThrownBy(() -> manager.authenticate(ApiKeyAuthenticationToken.unauthenticated(FOREIGN)))
                .isInstanceOf(ProviderNotFoundException.class)
                .hasMessageContaining("ApiKeyAuthenticationToken");
    }

    @Test
    void badCredentialsAreRememberedAndTheNextProviderIsStillAsked() {
        ProviderManager manager = new ProviderManager(ours, other);

        Authentication result = manager.authenticate(ApiKeyAuthenticationToken.unauthenticated(UNKNOWN));

        // Our "no" was not final: the second provider said yes. Order and trust matter.
        assertThat(other.asked).hasSize(1);
        assertThat(result.isAuthenticated()).isTrue();
    }

    @Test
    void anAccountStatusExceptionStopsTheSearch() {
        ProviderManager manager = new ProviderManager(ours, other);

        assertThatThrownBy(() -> manager.authenticate(ApiKeyAuthenticationToken.unauthenticated(REVOKED)))
                .isInstanceOf(DisabledException.class);
        assertThat(other.asked).isEmpty();
    }

    @Test
    void aProviderThatDoesNotSupportTheTokenIsNeverAsked() {
        RecordingProvider passwordsOnly = new RecordingProvider() {
            @Override
            public boolean supports(Class<?> authentication) {
                return false;
            }
        };
        ProviderManager manager = new ProviderManager(passwordsOnly, ours);

        assertThatThrownBy(() -> manager.authenticate(ApiKeyAuthenticationToken.unauthenticated(UNKNOWN)))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(passwordsOnly.asked).isEmpty();
    }

    static class RecordingProvider implements AuthenticationProvider {

        final List<Authentication> asked = new ArrayList<>();

        @Override
        public Authentication authenticate(Authentication authentication) {
            asked.add(authentication);
            return ApiKeyAuthenticationToken.authenticated("other-system-client",
                    AuthorityUtils.createAuthorityList("ROLE_PARTNER"));
        }

        @Override
        public boolean supports(Class<?> authentication) {
            return ApiKeyAuthenticationToken.class.isAssignableFrom(authentication);
        }
    }
}
