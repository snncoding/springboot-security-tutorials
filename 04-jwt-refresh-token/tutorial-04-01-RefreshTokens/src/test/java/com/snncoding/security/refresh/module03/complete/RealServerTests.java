package com.snncoding.security.refresh.module03.complete;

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
 * 03.11: the API as a real client sees it. A running Tomcat, real headers, the real clock.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RealServerTests {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void loginThenCallTheApiWithTheToken() throws Exception {
        HttpResponse<String> login = send(HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"bob\",\"password\":\"bob-password\"}"))
                .build());
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.headers().firstValue("Set-Cookie")).isEmpty();
        String token = JsonPath.read(login.body(), "$.access_token");

        HttpResponse<String> users = send(HttpRequest.newBuilder(uri("/api/admin/users"))
                .header("Authorization", "Bearer " + token).build());
        assertThat(users.statusCode()).isEqualTo(200);
        assertThat(users.headers().firstValue("Set-Cookie")).isEmpty();
    }

    @Test
    void a401CarriesTheBearerChallenge() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/me")).build());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer realm=\"bookshop\"");
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
    }

    @Test
    void anInvalidTokenOnARealServerGetsTheProblemBodyToo() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/me"))
                .header("Authorization", "Bearer abc.def.ghi").build());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("The access token is invalid");
    }

    @Test
    void thePreflightOfTheSpaIsAnsweredWithoutAToken() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/orders"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type")
                .build());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).contains("http://localhost:5173");
    }
}
