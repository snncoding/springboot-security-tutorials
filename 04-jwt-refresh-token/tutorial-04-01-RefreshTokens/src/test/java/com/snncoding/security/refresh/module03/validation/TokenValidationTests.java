package com.snncoding.security.refresh.module03.validation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.JWTClaimsSet;
import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.TestTokens;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

/**
 * 03.04 Validation: every way a token can be wrong, and the one way it can be right.
 */
class TokenValidationTests extends ApiTestSupport {

    private static final String INVALID = "Bearer realm=\"bookshop\", error=\"invalid_token\", "
            + "error_description=\"The access token is invalid\"";

    private JWTClaimsSet claims(UnaryOperator<JWTClaimsSet.Builder> change) {
        return TestTokens.claims("alice", List.of("USER"), clock.instant(), change);
    }

    private void assertRefused(String token) throws Exception {
        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", INVALID))
                .andExpect(jsonPath("$.detail").value("The access token is invalid"));
    }

    @Test
    void aTokenSignedWithOurKeyAndCorrectClaimsIsAccepted() throws Exception {
        // Built by hand, not by the AccessTokenService: the server trusts the KEY, not the code that made it.
        String token = TestTokens.hs256(TestTokens.TEST_SECRET, claims(b -> b));

        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void aTokenSignedWithAnotherKeyIsRefused() throws Exception {
        assertRefused(TestTokens.hs256(TestTokens.OTHER_SECRET, claims(b -> b)));
    }

    @Test
    void anUnsignedTokenWithAlgNoneIsRefused() throws Exception {
        assertRefused(TestTokens.unsigned(claims(b -> b)));
    }

    @Test
    void anotherHmacAlgorithmIsRefusedEvenWithOurKey() throws Exception {
        // HS512 with OUR key: a correct signature, but not the algorithm we pinned.
        byte[] longKey = new byte[64];
        System.arraycopy(TestTokens.TEST_SECRET, 0, longKey, 0, TestTokens.TEST_SECRET.length);
        assertRefused(TestTokens.sign(JWSAlgorithm.HS512, longKey, claims(b -> b)));
        assertRefused(TestTokens.sign(JWSAlgorithm.HS384, TestTokens.TEST_SECRET.length >= 48
                ? TestTokens.TEST_SECRET : longKey, claims(b -> b)));
    }

    @Test
    void anRsaSignedTokenIsRefused() throws Exception {
        assertRefused(TestTokens.rs256(claims(b -> b)));
    }

    @Test
    void aChangedPayloadIsRefused() throws Exception {
        String token = TestTokens.hs256(TestTokens.TEST_SECRET, claims(b -> b));
        assertRefused(TestTokens.withPayload(token, TestTokens.payloadJson(token).replace("alice", "bob")));
    }

    @Test
    void aWrongIssuerIsRefused() throws Exception {
        assertRefused(TestTokens.hs256(TestTokens.TEST_SECRET, claims(b -> b.issuer("https://evil.example"))));
    }

    @Test
    void aWrongAudienceIsRefused() throws Exception {
        assertRefused(TestTokens.hs256(TestTokens.TEST_SECRET, claims(b -> b.audience("another-api"))));
    }

    @Test
    void aTokenWithoutExpIsRefused() throws Exception {
        assertRefused(TestTokens.hs256(TestTokens.TEST_SECRET, claims(b -> b.expirationTime(null))));
    }

    @Test
    void aTokenWithoutSubjectIsRefused() throws Exception {
        assertRefused(TestTokens.hs256(TestTokens.TEST_SECRET, claims(b -> b.subject(null))));
    }

    @Test
    void aTokenNotValidYetIsRefused() throws Exception {
        assertRefused(TestTokens.hs256(TestTokens.TEST_SECRET,
                claims(b -> b.notBeforeTime(java.util.Date.from(clock.instant().plusSeconds(600))))));
    }

    @Test
    void textThatIsNotAJwtIsRefused() throws Exception {
        assertRefused("not-a-jwt");
        assertRefused("a.b.c");
    }
}
