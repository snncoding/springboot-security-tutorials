package com.snncoding.security.refresh.module03.generation;

import static org.assertj.core.api.Assertions.assertThat;

import com.snncoding.security.refresh.RefreshTokensApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * 03.03: a signing key that is too short stops the application at startup, not at the first login.
 */
class SigningKeyTests {

    @Test
    void aKeyShorterThan256BitsStopsTheApplication() {
        Throwable failure = null;
        try (var context = new SpringApplicationBuilder(RefreshTokensApplication.class)
                .profiles("test")
                .run("--bookshop.jwt.secret=c2hvcnQtc2VjcmV0",   // "short-secret": 12 bytes
                        "--spring.datasource.url=jdbc:h2:mem:short-key",
                        "--server.port=0")) {
            // not reached
        }
        catch (Exception ex) {
            failure = ex;
        }
        assertThat(failure).isNotNull();
        Throwable root = failure;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        assertThat(root).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 256 bits").hasMessageContaining("is 96 bits");
    }
}
