package com.snncoding.security.passwordencoder.passwords;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static com.snncoding.security.passwordencoder.BasicAuth.basic;
import static com.snncoding.security.passwordencoder.BasicAuth.bob;
import static com.snncoding.security.passwordencoder.BasicAuth.dave;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * dave's legacy {noop} password is re-encoded with BCrypt on his first successful login.
 * Each test gets a fresh application context, so every test starts with dave still on {noop}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class PasswordUpgradeTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    void daveStartsWithAPlainTextPassword() {
        assertThat(storedPasswordOfDave()).isEqualTo("{noop}dave-password");
    }

    @Test
    void aSuccessfulLoginUpgradesThePasswordToBcrypt() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, dave()))
                .andExpect(status().isOk());

        assertThat(storedPasswordOfDave()).startsWith("{bcrypt}$2a$10$");
        // Same password, new storage: dave logs in exactly as before.
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, dave()))
                .andExpect(status().isOk());
    }

    @Test
    void aFailedLoginChangesNothing() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("dave", "wrong")))
                .andExpect(status().isUnauthorized());

        assertThat(storedPasswordOfDave()).isEqualTo("{noop}dave-password");
    }

    @Test
    void theAdminEndpointShowsTheFormatChange() throws Exception {
        mockMvc.perform(get("/api/admin/users/dave").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(jsonPath("$.passwordFormat").value("noop"));

        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, dave()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/users/dave").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(jsonPath("$.passwordFormat").value("bcrypt"));
    }

    @Test
    void bcryptHashesAreNotUpgradedAgain() throws Exception {
        String before = userDetailsService.loadUserByUsername("bob").getPassword();

        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk());

        assertThat(userDetailsService.loadUserByUsername("bob").getPassword()).isEqualTo(before);
    }

    private String storedPasswordOfDave() {
        return userDetailsService.loadUserByUsername("dave").getPassword();
    }
}
