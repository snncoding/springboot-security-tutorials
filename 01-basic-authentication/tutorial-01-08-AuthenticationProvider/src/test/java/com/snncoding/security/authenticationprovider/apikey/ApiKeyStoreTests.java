package com.snncoding.security.authenticationprovider.apikey;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static com.snncoding.security.authenticationprovider.ApiKeys.REPORTS;
import static com.snncoding.security.authenticationprovider.ApiKeys.UNKNOWN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The key store of the application: only hashes are kept.
 */
@SpringBootTest
class ApiKeyStoreTests {

    @Autowired
    private ApiKeyStore apiKeyStore;

    @Test
    void theStoreKnowsTwoClients() {
        assertThat(apiKeyStore.clients()).extracting(ApiClient::clientId)
                .containsExactly("partner-reports", "partner-reports-2025");
    }

    @Test
    void noKeyIsStoredInClearText() {
        assertThat(apiKeyStore.clients()).allSatisfy(client -> {
            assertThat(client.keyHash()).hasSize(64).matches("[0-9a-f]+");
            assertThat(client.keyHash()).doesNotContain("bks_");
        });
    }

    @Test
    void aKeyIsFoundByItsHash() {
        assertThat(apiKeyStore.findByKey(REPORTS)).hasValueSatisfying(
                client -> assertThat(client.clientId()).isEqualTo("partner-reports"));
        assertThat(apiKeyStore.findByKey(UNKNOWN)).isEmpty();
    }
}
