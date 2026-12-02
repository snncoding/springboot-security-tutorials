package com.snncoding.security.defaultsecurity.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.SecurityProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

/**
 * Sends real HTTP-like requests through the security filters and checks what the default security does.
 * <p>
 * The Authorization header is built by hand on purpose, so you can see exactly what HTTP Basic sends.
 * Tutorial 01.14 replaces this with the helpers of spring-security-test.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HelloControllerSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecurityProperties securityProperties;

    @Test
    void requestWithoutCredentialsIsRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/hello"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")));
    }

    @Test
    void requestWithGeneratedPasswordSucceeds() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("user", generatedPassword())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Hello, you are authenticated!"));
    }

    @Test
    void requestWithWrongPasswordIsRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("user", "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requestWithUnknownUserIsRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("admin", generatedPassword())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void endpointNamedPublicIsStillProtected() throws Exception {
        mockMvc.perform(get("/api/public/status"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void browserRequestIsRedirectedToTheDefaultLoginPage() throws Exception {
        mockMvc.perform(get("/api/hello").accept(MediaType.TEXT_HTML))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void defaultLoginPageIsGenerated() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Please sign in")));
    }

    /**
     * The CsrfFilter rejects the request with 403 before the credentials are even checked.
     * MockMvc shows that 403 directly. A real server forwards the 403 to /error, which is also
     * protected, so curl and Postman see 401 instead. See README, "Request Flow".
     */
    @Test
    void postWithoutCsrfTokenIsRejectedWith403EvenWithValidCredentials() throws Exception {
        mockMvc.perform(post("/api/echo")
                        .header(HttpHeaders.AUTHORIZATION, basic("user", generatedPassword()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"hi\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void securityHeadersAreAddedToEveryResponse() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("user", generatedPassword())))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
    }

    @Test
    void swaggerUiAndApiDocsAreProtectedToo() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, basic("user", generatedPassword())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Tutorial 01.01 - Default Security"));
    }

    private String generatedPassword() {
        return securityProperties.getUser().getPassword();
    }

    private static String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
