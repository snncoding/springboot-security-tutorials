package com.snncoding.security.formlogin.login;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * The login as a real browser sees it: a running Tomcat, real cookies, real headers.
 * <p>
 * MockMvc does not change the id of a session it was given; Tomcat does. This test proves the session fixation
 * protection of form login (02.01) and the cookie flags (02.06).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RealServerTests {

    private static final Pattern SESSION = Pattern.compile("JSESSIONID=([^;]+)");
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String find(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        assertThat(matcher.find()).as(pattern.pattern()).isTrue();
        return matcher.group(1);
    }

    private HttpResponse<String> postLogin(String sessionId, String csrf, String username, String password,
                                           boolean rememberMe) throws Exception {
        String form = "username=" + username + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8)
                + "&_csrf=" + URLEncoder.encode(csrf, StandardCharsets.UTF_8) + (rememberMe ? "&remember-me=on" : "");
        return client.send(HttpRequest.newBuilder(uri("/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Cookie", "JSESSIONID=" + sessionId)
                .POST(HttpRequest.BodyPublishers.ofString(form)).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void theSessionIdChangesAtLogin() throws Exception {
        HttpResponse<String> page = client.send(HttpRequest.newBuilder(uri("/login")).build(),
                HttpResponse.BodyHandlers.ofString());
        String before = find(SESSION, String.join(";", page.headers().allValues("Set-Cookie")));
        String csrf = find(CSRF, page.body());

        HttpResponse<String> login = postLogin(before, csrf, "alice", "alice-password", false);

        assertThat(login.statusCode()).isEqualTo(302);
        assertThat(login.headers().firstValue("Location")).hasValue("/account");
        String after = find(SESSION, String.join(";", login.headers().allValues("Set-Cookie")));
        assertThat(after).as("session fixation protection").isNotEqualTo(before);
    }

    @Test
    void theCookiesAreHttpOnly() throws Exception {
        HttpResponse<String> page = client.send(HttpRequest.newBuilder(uri("/login")).build(),
                HttpResponse.BodyHandlers.ofString());
        String session = find(SESSION, String.join(";", page.headers().allValues("Set-Cookie")));

        HttpResponse<String> login = postLogin(session, find(CSRF, page.body()), "bob", "bob-password", true);

        List<String> cookies = login.headers().allValues("Set-Cookie");
        assertThat(cookies).anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("HttpOnly"));
        assertThat(cookies).anySatisfy(c -> assertThat(c).startsWith("remember-me=").contains("HttpOnly")
                .contains("Max-Age=1209600"));
    }

    @Test
    void aProtectedPageRedirectsToTheLoginPage() throws Exception {
        HttpResponse<String> response = client.send(HttpRequest.newBuilder(uri("/account")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValue("/login");
    }

    @Test
    void aFormWithoutTokenShowsTheAccessDeniedPage() throws Exception {
        HttpResponse<String> response = client.send(HttpRequest.newBuilder(uri("/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=alice&password=alice-password")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).contains("Access denied");
    }
}
