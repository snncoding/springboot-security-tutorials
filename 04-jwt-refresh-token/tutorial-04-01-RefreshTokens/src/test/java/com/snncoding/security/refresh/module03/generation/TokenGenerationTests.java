package com.snncoding.security.refresh.module03.generation;

import static org.assertj.core.api.Assertions.assertThat;

import com.snncoding.security.refresh.MutableClock;
import com.snncoding.security.refresh.TestClockConfig;
import com.snncoding.security.refresh.token.AccessToken;
import com.snncoding.security.refresh.token.AccessTokenService;
import com.snncoding.security.refresh.token.AccessTokenVerifier;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;

/**
 * 03.03 Token Generation: the AccessTokenService, without HTTP.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestClockConfig.class)
class TokenGenerationTests {

    @Autowired
    private AccessTokenService tokens;

    @Autowired
    private AccessTokenVerifier verifier;

    @Autowired
    private MutableClock clock;

    private static UsernamePasswordAuthenticationToken loggedIn(String user, String... authorities) {
        return UsernamePasswordAuthenticationToken.authenticated(user, null,
                AuthorityUtils.createAuthorityList(authorities));
    }

    @Test
    void anIssuedTokenVerifiesWithTheSameKey() {
        AccessToken token = tokens.issue(loggedIn("alice", "ROLE_USER", "FACTOR_PASSWORD"), "test-session");

        Jwt jwt = verifier.verify(token.value());

        assertThat(jwt.getSubject()).isEqualTo("alice");
        assertThat(jwt.getId()).isEqualTo(token.tokenId());
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("USER");
    }

    @Test
    void theTokenLivesExactlyTheConfiguredFifteenMinutes() {
        clock.reset();
        AccessToken token = tokens.issue(loggedIn("alice", "ROLE_USER"), "test-session");

        assertThat(token.issuedAt()).isEqualTo(clock.instant().truncatedTo(ChronoUnit.SECONDS));
        assertThat(Duration.between(token.issuedAt(), token.expiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void theHeaderNamesTheAlgorithmAndTheType() {
        Jwt jwt = verifier.verify(tokens.issue(loggedIn("bob", "ROLE_ADMIN", "ROLE_USER"), "test-session").value());

        assertThat(jwt.getHeaders()).containsEntry("alg", "HS256").containsEntry("typ", "JWT");
    }

    @Test
    void aUserWithoutRolesGetsAnEmptyRolesClaim() {
        Jwt jwt = verifier.verify(tokens.issue(loggedIn("nobody"), "test-session").value());

        assertThat(jwt.getClaimAsStringList("roles")).isEmpty();
    }
}
