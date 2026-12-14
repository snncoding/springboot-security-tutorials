package com.snncoding.security.refresh.module03.complete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.snncoding.security.refresh.ApiTestSupport;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 03.11 Complete App: the access matrix of Chapter 6, one row per caller, one column per endpoint.
 * Every token comes from a real login.
 */
class AccessMatrixTests extends ApiTestSupport {

    private final Map<String, String> tokens = new HashMap<>();

    private String tokenOf(String caller) throws Exception {
        return tokens.computeIfAbsent(caller, name -> {
            try {
                return tokenFor(name, passwordOf(name));
            }
            catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
            // caller,     endpoint,               status
            "anonymous,    /api/public/books,      200",
            "anonymous,    /api/me,                401",
            "anonymous,    /api/orders,            401",
            "anonymous,    /api/support/tickets,   401",
            "anonymous,    /api/admin/users,       401",
            "alice,        /api/public/books,      200",
            "alice,        /api/me,                200",
            "alice,        /api/orders,            200",
            "alice,        /api/support/tickets,   403",
            "alice,        /api/admin/users,       403",
            "erin,         /api/orders,            200",
            "erin,         /api/admin/users,       403",
            "bob,          /api/me,                200",
            "bob,          /api/orders,            200",
            "bob,          /api/support/tickets,   200",
            "bob,          /api/admin/users,       200",
            "dave,         /api/me,                200",
            "dave,         /api/orders,            403",
            "dave,         /api/support/tickets,   200",
            "dave,         /api/admin/users,       403",
            "expired-bob,  /api/admin/users,       401",
            "expired-bob,  /api/public/books,      401",
            "forged-admin, /api/admin/users,       401",
            "forged-admin, /api/public/books,      401"})
    void matrix(String caller, String endpoint, int expectedStatus) throws Exception {
        MockHttpServletRequestBuilder request = get(endpoint);
        switch (caller) {
            case "anonymous" -> {
            }
            case "expired-bob" -> {
                String token = tokenOf("bob");
                clock.advance(Duration.ofMinutes(16));
                request.with(bearer(token));
            }
            case "forged-admin" -> request.with(bearer(com.snncoding.security.refresh.TestTokens.hs256(
                    com.snncoding.security.refresh.TestTokens.OTHER_SECRET,
                    com.snncoding.security.refresh.TestTokens.claims("mallory", java.util.List.of("ADMIN"),
                            clock.instant(), b -> b))));
            default -> request.with(bearer(tokenOf(caller)));
        }

        int status = mockMvc.perform(request).andReturn().getResponse().getStatus();

        assertThat(status).as(caller + " " + endpoint).isEqualTo(expectedStatus);
    }
}
