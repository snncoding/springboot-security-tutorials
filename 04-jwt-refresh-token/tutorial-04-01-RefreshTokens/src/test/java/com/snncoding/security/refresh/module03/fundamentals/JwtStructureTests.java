package com.snncoding.security.refresh.module03.fundamentals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.TestTokens;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * 03.01 JWT Fundamentals: three Base64URL parts, readable by everybody, protected by the signature only.
 */
class JwtStructureTests extends ApiTestSupport {

    @Test
    void aTokenHasThreeBase64UrlPartsSeparatedByDots() throws Exception {
        String token = tokenFor("alice", "alice-password");

        String[] parts = token.split("\\.");
        assertThat(parts).hasSize(3);
        // Base64URL: no '+', no '/', no '=' padding. That is why a token fits into a header or a URL.
        assertThat(token).matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+");
    }

    @Test
    void theHeaderAndThePayloadArePlainJsonThatAnybodyCanDecode() throws Exception {
        String token = tokenFor("alice", "alice-password");
        String[] parts = token.split("\\.");

        String header = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);

        assertThat(header).contains("\"alg\":\"HS256\"").contains("\"typ\":\"JWT\"");
        assertThat(payload).contains("\"sub\":\"alice\"").contains("\"roles\":[\"USER\"]");
    }

    @Test
    void theDecodeEndpointShowsTheContentButVerifiesNothing() throws Exception {
        String token = tokenFor("bob", "bob-password");

        mockMvc.perform(post("/api/public/jwt/decode").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.header.alg").value("HS256"))
                .andExpect(jsonPath("$.payload.sub").value("bob"))
                .andExpect(jsonPath("$.payload.roles[1]").value("USER"))
                .andExpect(jsonPath("$.signatureBytes").value(32))
                .andExpect(jsonPath("$.verified").value(false));
    }

    @Test
    void theDecodeEndpointHappilyDecodesAForgedToken() throws Exception {
        // Signed with somebody else's key: decoding still works. Decoding is not verifying.
        String forged = TestTokens.hs256(TestTokens.OTHER_SECRET,
                TestTokens.claims("mallory", java.util.List.of("ADMIN"), clock.instant(), b -> b));

        mockMvc.perform(post("/api/public/jwt/decode").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + forged + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.verified").value(false));

        // ... but the API refuses it.
        mockMvc.perform(get("/api/admin/users").with(bearer(forged)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void textThatIsNotAJwtIsABadRequest() throws Exception {
        mockMvc.perform(post("/api/public/jwt/decode").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"hello\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A JWT has three parts separated by dots, this one has 1"));
    }

    @Test
    void theSignatureProtectsThePayload() throws Exception {
        String token = tokenFor("alice", "alice-password");
        // alice makes herself an administrator by editing the payload. The signature no longer matches.
        String tampered = TestTokens.withPayload(token,
                TestTokens.payloadJson(token).replace("\"roles\":[\"USER\"]", "\"roles\":[\"ADMIN\",\"USER\"]"));

        mockMvc.perform(get("/api/admin/users").with(bearer(tampered)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isOk());
    }
}
