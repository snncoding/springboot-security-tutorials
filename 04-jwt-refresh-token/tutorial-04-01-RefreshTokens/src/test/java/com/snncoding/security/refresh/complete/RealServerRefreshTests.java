package com.snncoding.security.refresh.complete;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * 04.07: login, refresh and logout as a real client sees them: a running Tomcat, real headers, the real clock.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RealServerRefreshTests {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> post(String path, String json, String bearer) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (bearer != null) {
            request.header("Authorization", "Bearer " + bearer);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void loginRefreshLogout() throws Exception {
        HttpResponse<String> login = post("/api/auth/login",
                "{\"username\":\"alice\",\"password\":\"alice-password\"}", null);
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(login.headers().firstValue("Set-Cookie")).isEmpty();
        String refreshToken = JsonPath.read(login.body(), "$.refresh_token");

        HttpResponse<String> refreshed = post("/api/auth/refresh",
                "{\"refresh_token\":\"" + refreshToken + "\"}", null);
        assertThat(refreshed.statusCode()).isEqualTo(200);
        String newRefreshToken = JsonPath.read(refreshed.body(), "$.refresh_token");

        HttpResponse<String> reused = post("/api/auth/refresh", "{\"refresh_token\":\"" + refreshToken + "\"}", null);
        assertThat(reused.statusCode()).isEqualTo(400);
        assertThat(reused.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        assertThat(reused.body()).contains("invalid_grant");

        HttpResponse<String> logout = post("/api/auth/logout",
                "{\"refresh_token\":\"" + newRefreshToken + "\"}", null);
        assertThat(logout.statusCode()).isEqualTo(204);
    }
}
