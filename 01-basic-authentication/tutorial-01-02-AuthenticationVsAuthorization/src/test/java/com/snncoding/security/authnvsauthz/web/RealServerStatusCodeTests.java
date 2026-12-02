package com.snncoding.security.authnvsauthz.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static com.snncoding.security.authnvsauthz.BasicAuth.alice;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts a real Tomcat on a random port and calls it over HTTP.
 * <p>
 * MockMvc does not perform the servlet forward to /error. A real server does, and in tutorial 01.01 that
 * forward turned a 403 into a 401. Because SecurityConfig permits /error, the real server now reports the
 * honest status codes, and Spring Boot's JSON error body tells us which one.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealServerStatusCodeTests {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void anonymousCallerOnAdminEndpointGets401() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/admin/report")).build());

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void aliceOnAdminEndpointGets403WithJsonErrorBody() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/admin/report"))
                .header("Authorization", alice())
                .build());

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).contains("\"status\":403").contains("Forbidden");
    }

    @Test
    void aliceOnUserEndpointGets200() throws Exception {
        HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/user/profile"))
                .header("Authorization", alice())
                .build());

        assertThat(response.statusCode()).isEqualTo(200);
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
