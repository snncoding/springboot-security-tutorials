package com.snncoding.security.refresh.module03.claims;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.TestTokens;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 03.02 Claims: the registered claims of RFC 7519, one private claim, and nothing secret.
 */
class ClaimsTests extends ApiTestSupport {

    @Test
    void theTokenCarriesTheRegisteredClaims() throws Exception {
        String payload = TestTokens.payloadJson(tokenFor("alice", "alice-password"));
        Map<String, Object> claims = JsonPath.read(payload, "$");

        assertThat(claims).containsEntry("iss", "http://localhost:8080")
                .containsEntry("sub", "alice")
                .containsEntry("aud", "bookshop-clients")
                .containsKeys("iat", "exp", "jti");
        // NumericDate: seconds since 1970, not milliseconds, not text.
        assertThat(claims.get("exp")).isInstanceOf(Integer.class);
    }

    @Test
    void theRolesClaimHasTheRolesWithoutThePrefix() throws Exception {
        String payload = TestTokens.payloadJson(tokenFor("bob", "bob-password"));

        List<String> roles = JsonPath.read(payload, "$.roles");
        assertThat(roles).containsExactly("ADMIN", "USER");
    }

    @Test
    void factorAuthoritiesAreNotRoles() throws Exception {
        // Spring Security 7 adds FACTOR_PASSWORD to a password login. It says how the user logged in,
        // not what the user may do, so it does not go into the roles claim.
        String payload = TestTokens.payloadJson(tokenFor("alice", "alice-password"));

        assertThat(payload).doesNotContain("FACTOR").doesNotContain("ROLE_");
    }

    @Test
    void thePayloadContainsNothingSecret() throws Exception {
        String payload = TestTokens.payloadJson(tokenFor("alice", "alice-password"));

        assertThat(payload).doesNotContain("password").doesNotContain("bcrypt").doesNotContain("@bookshop");
    }

    @Test
    void everyTokenHasItsOwnId() throws Exception {
        String first = JsonPath.read(TestTokens.payloadJson(tokenFor("alice", "alice-password")), "$.jti");
        String second = JsonPath.read(TestTokens.payloadJson(tokenFor("alice", "alice-password")), "$.jti");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void theApiShowsTheVerifiedClaimsOfTheCaller() throws Exception {
        String token = tokenFor("dave", "dave-password");

        mockMvc.perform(get("/api/me/claims").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value("dave"))
                .andExpect(jsonPath("$.roles[0]").value("SUPPORT"))
                .andExpect(jsonPath("$.aud[0]").value("bookshop-clients"));
    }
}
