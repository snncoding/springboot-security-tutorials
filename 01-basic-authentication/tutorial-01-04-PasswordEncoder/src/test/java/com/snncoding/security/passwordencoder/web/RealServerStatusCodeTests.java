package com.snncoding.security.passwordencoder.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static com.snncoding.security.passwordencoder.BasicAuth.alice;
import static com.snncoding.security.passwordencoder.BasicAuth.bob;
import static com.snncoding.security.passwordencoder.BasicAuth.carol;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts a real Tomcat on a random port and calls the admin report as each of the three users.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealServerStatusCodeTests {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void bobOnAdminEndpointGets200() throws Exception {
        HttpResponse<String> response = callAdminReport(bob());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("Admin report");
    }

    @Test
    void aliceOnAdminEndpointGets403() throws Exception {
        HttpResponse<String> response = callAdminReport(alice());

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).contains("\"status\":403");
    }

    @Test
    void disabledCarolOnAdminEndpointGets401() throws Exception {
        HttpResponse<String> response = callAdminReport(carol());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).hasValueSatisfying(
                value -> assertThat(value).startsWith("Basic"));
    }

    private HttpResponse<String> callAdminReport(String authorization) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/report"))
                .header("Authorization", authorization)
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
