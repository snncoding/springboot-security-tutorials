package com.snncoding.security.formlogin.login;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.snncoding.security.formlogin.WebTestSupport;
import org.junit.jupiter.api.Test;

/**
 * 02.02 Custom Login Page: GET /login is OUR Thymeleaf page; POST /login is still Spring's filter.
 */
class LoginPageTests extends WebTestSupport {

    @Test
    void ourPageReplacesTheGeneratedOne() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>Log in · Bookshop</title>")))
                // The page Spring generates says "Please sign in". It is gone.
                .andExpect(content().string(not(containsString("Please sign in"))));
    }

    @Test
    void theFormHasTheFieldsTheFilterReads() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(content().string(containsString("action=\"/login\" method=\"post\"")))
                .andExpect(content().string(containsString("name=\"username\"")))
                .andExpect(content().string(containsString("name=\"password\"")))
                .andExpect(content().string(containsString("name=\"remember-me\"")))
                // 02.12: Thymeleaf added the CSRF token.
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void theMessagesComeFromQueryParameters() throws Exception {
        mockMvc.perform(get("/login").param("error", ""))
                .andExpect(content().string(containsString("Invalid username or password.")));
        mockMvc.perform(get("/login").param("logout", ""))
                .andExpect(content().string(containsString("You have been logged out.")));
        mockMvc.perform(get("/login").param("verified", ""))
                .andExpect(content().string(containsString("Your email address is verified.")));
        mockMvc.perform(get("/login").param("reset", ""))
                .andExpect(content().string(containsString("Your password was changed.")));
    }

    @Test
    void theLoginPageWithAQueryStringIsPublicToo() throws Exception {
        // A real query string, as the browser sends it after the failure handler's redirect.
        mockMvc.perform(get("/login?error"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invalid username or password.")));
        mockMvc.perform(get("/login?logout")).andExpect(status().isOk());
    }

    @Test
    void withoutParametersThereIsNoMessage() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(content().string(not(containsString("Invalid username or password."))));
    }

    @Test
    void thePageLinksTheAccountFlows() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(content().string(containsString("href=\"/password/forgot\"")))
                .andExpect(content().string(containsString("href=\"/register\"")))
                .andExpect(content().string(containsString("href=\"/verify/resend\"")));
    }
}
