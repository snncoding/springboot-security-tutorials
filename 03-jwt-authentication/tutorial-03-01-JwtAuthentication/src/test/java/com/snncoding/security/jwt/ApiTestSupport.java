package com.snncoding.security.jwt;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * What every API test needs: the whole application with an in-memory database (profile "test"), MockMvc
 * running through the real security filter chain, a clock the test can move, and helpers for the login and
 * the Bearer header.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
public abstract class ApiTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected MutableClock clock;

    @BeforeEach
    void resetTheClock() {
        clock.reset();
    }

    /** POST /api/auth/login with a JSON body. */
    protected MvcResult login(String username, String password) throws Exception {
        String body = "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();
    }

    /** Logs in and returns the access token. Fails the test if the login fails. */
    protected String tokenFor(String username, String password) throws Exception {
        MvcResult result = login(username, password);
        if (result.getResponse().getStatus() != 200) {
            throw new AssertionError("Login of " + username + " failed: " + result.getResponse().getStatus());
        }
        return JsonPath.read(result.getResponse().getContentAsString(), "$.access_token");
    }

    /** Adds {@code Authorization: Bearer <token>} to a MockMvc request. */
    protected static RequestPostProcessor bearer(String token) {
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
            return request;
        };
    }

    /** The passwords of the seed users (V2__seed_users.sql). */
    protected static String passwordOf(String username) {
        return "erin".equals(username) ? "bücher:2026" : username + "-password";
    }
}
