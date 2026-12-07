package com.snncoding.security.authenticationprovider.apikey;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import static com.snncoding.security.authenticationprovider.ApiKeys.FOREIGN;
import static com.snncoding.security.authenticationprovider.ApiKeys.REPORTS;
import static com.snncoding.security.authenticationprovider.ApiKeys.REVOKED;
import static com.snncoding.security.authenticationprovider.ApiKeys.UNKNOWN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The provider on its own: no Spring context, no HTTP. A provider is a plain object with two methods.
 */
class ApiKeyAuthenticationProviderTests {

    private final ApiKeyStore store = new ApiKeyStore(List.of(
            new ApiClient("partner-reports", ApiKeyStore.sha256(REPORTS), List.of("PARTNER"), false),
            new ApiClient("partner-reports-2025", ApiKeyStore.sha256(REVOKED), List.of("PARTNER"), true)));

    private final ApiKeyAuthenticationProvider provider = new ApiKeyAuthenticationProvider(store);

    // ---- supports(...): which questions this provider is shown ----------------------------------

    @Test
    void itSupportsApiKeyTokens() {
        assertThat(provider.supports(ApiKeyAuthenticationToken.class)).isTrue();
    }

    @Test
    void itDoesNotSupportUserNamesAndPasswords() {
        assertThat(provider.supports(UsernamePasswordAuthenticationToken.class)).isFalse();
    }

    // ---- authenticate(...): the three possible answers --------------------------------------------

    @Test
    void aValidKeyReturnsANewAuthenticatedTokenForTheClient() {
        ApiKeyAuthenticationToken attempt = ApiKeyAuthenticationToken.unauthenticated(REPORTS);

        Authentication result = provider.authenticate(attempt);

        assertThat(result).isNotSameAs(attempt).isInstanceOf(ApiKeyAuthenticationToken.class);
        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getName()).isEqualTo("partner-reports");
        assertThat(result.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_PARTNER");
        assertThat(result.getCredentials()).isNull();
    }

    @Test
    void anUnknownKeyIsBadCredentials() {
        assertThatThrownBy(() -> provider.authenticate(ApiKeyAuthenticationToken.unauthenticated(UNKNOWN)))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void aRevokedKeyIsDisabled() {
        assertThatThrownBy(() -> provider.authenticate(ApiKeyAuthenticationToken.unauthenticated(REVOKED)))
                .isInstanceOf(DisabledException.class)
                .hasMessageContaining("partner-reports-2025");
    }

    @Test
    void aKeyInAnotherFormatIsNotOursSoTheProviderAbstains() {
        assertThat(provider.authenticate(ApiKeyAuthenticationToken.unauthenticated(FOREIGN))).isNull();
    }

    // ---- the token ---------------------------------------------------------------------------------

    @Test
    void theQuestionShowsOnlyAMaskedKeyAsItsName() {
        ApiKeyAuthenticationToken attempt = ApiKeyAuthenticationToken.unauthenticated(REPORTS);

        assertThat(attempt.isAuthenticated()).isFalse();
        assertThat(attempt.getName()).isEqualTo("bks_...8036");
        assertThat(attempt.getCredentials()).isEqualTo(REPORTS);
    }

    @Test
    void shortKeysAreMaskedCompletely() {
        assertThat(ApiKeyAuthenticationToken.unauthenticated("abc").getName()).isEqualTo("****");
    }

    @Test
    void nobodyCanSimplyDeclareATokenAuthenticated() {
        ApiKeyAuthenticationToken attempt = ApiKeyAuthenticationToken.unauthenticated(REPORTS);

        assertThatThrownBy(() -> attempt.setAuthenticated(true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void erasingTheCredentialsRemovesTheKey() {
        ApiKeyAuthenticationToken attempt = ApiKeyAuthenticationToken.unauthenticated(REPORTS);

        attempt.eraseCredentials();

        assertThat(attempt.getCredentials()).isNull();
    }
}
