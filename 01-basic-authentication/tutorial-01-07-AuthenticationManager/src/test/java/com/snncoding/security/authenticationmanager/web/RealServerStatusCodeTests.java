package com.snncoding.security.authenticationmanager.web;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static com.snncoding.security.authenticationmanager.BasicAuth.alice;
import static com.snncoding.security.authenticationmanager.BasicAuth.bob;
import static com.snncoding.security.authenticationmanager.BasicAuth.carol;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts a real Tomcat on a random port and calls the API as a real HTTP client would.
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

    @Test
    void anonymousCallerGetsTheChallengeAndNoCookie() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/hello")).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate"))
                .hasValue("Basic realm=\"Bookshop API\", charset=\"UTF-8\"");
        assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
    }

    @Test
    void webPagesRedirectToTheLoginPageOnTheRealServer() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/account")).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // The web chain answers: a redirect to its login page, and a session cookie for the request cache.
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValueSatisfying(
                value -> assertThat(value).endsWith("/login"));
        assertThat(response.headers().firstValue("Set-Cookie")).hasValueSatisfying(
                value -> assertThat(value).startsWith("JSESSIONID="));
    }

    private HttpResponse<String> callAdminReport(String authorization) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/admin/report"))
                .header("Authorization", authorization)
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
