package com.snncoding.security.completeapp.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.snncoding.security.completeapp.ApiKeys;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * New in 01.09: the access matrix of the whole module, as one parameterized test.
 * <p>
 * One row per caller, one column per API endpoint. Every caller logs in for real (httpBasic() or the API key
 * header), so the row also proves the authentication part: users, passwords, account flags, keys.
 * The same table is printed in Chapter 3 of the guide.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ModuleMatrixTests {

    static final List<String> PATHS = List.of(
            "/api/public/whoami", "/api/hello", "/api/me", "/api/user/profile",
            "/api/support/tickets", "/api/reports/export", "/api/admin/report", "/api/partner/report");

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            # caller          | whoami | hello | me  | profile | tickets | export | admin | partner
            anonymous         | 200    | 401   | 401 | 401     | 401     | 401    | 401   | 401
            alice             | 200    | 200   | 200 | 200     | 403     | 403    | 403   | 403
            bob               | 200    | 200   | 200 | 200     | 200     | 200    | 200   | 403
            dave              | 200    | 200   | 200 | 403     | 200     | 403    | 403   | 403
            erin              | 200    | 200   | 200 | 200     | 403     | 403    | 403   | 403
            partner           | 200    | 200   | 200 | 403     | 403     | 403    | 403   | 200
            api-key           | 200    | 200   | 200 | 403     | 403     | 403    | 403   | 200
            revoked-api-key   | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
            carol-disabled    | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
            frank-locked      | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
            alice-wrong-pw    | 401    | 401   | 401 | 401     | 401     | 401    | 401   | 401
            """)
    void everyCallerOnEveryEndpoint(String caller, int whoami, int hello, int me, int profile, int tickets,
                                    int export, int admin, int partner) throws Exception {
        List<Integer> expected = List.of(whoami, hello, me, profile, tickets, export, admin, partner);
        List<Integer> actual = new ArrayList<>();
        for (String path : PATHS) {
            actual.add(mockMvc.perform(as(caller, get(path))).andReturn().getResponse().getStatus());
        }
        assertThat(actual).as("status codes of %s on %s", caller, PATHS).isEqualTo(expected);
    }

    private static MockHttpServletRequestBuilder as(String caller, MockHttpServletRequestBuilder request) {
        return switch (caller) {
            case "anonymous" -> request;
            case "alice" -> request.with(httpBasic("alice", "alice-password"));
            case "bob" -> request.with(httpBasic("bob", "bob-password"));
            case "dave" -> request.with(httpBasic("dave", "dave-password"));
            case "erin" -> request.with(httpBasic("erin", "bücher:2026"));
            case "partner" -> request.with(httpBasic("partner", "partner-password"));
            case "api-key" -> request.header(ApiKeys.HEADER, ApiKeys.REPORTS);
            case "revoked-api-key" -> request.header(ApiKeys.HEADER, ApiKeys.REVOKED);
            case "carol-disabled" -> request.with(httpBasic("carol", "carol-password"));
            case "frank-locked" -> request.with(httpBasic("frank", "frank-password"));
            case "alice-wrong-pw" -> request.with(httpBasic("alice", "wrong"));
            default -> throw new IllegalArgumentException(caller);
        };
    }
}
