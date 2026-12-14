package com.snncoding.security.refresh.module03.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.snncoding.security.refresh.ApiTestSupport;
import com.snncoding.security.refresh.security.JwtAuthentication;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 03.07 SecurityContext Integration: the token fills the SecurityContext for one request, and only one.
 */
class SecurityContextIntegrationTests extends ApiTestSupport {

    @Test
    void theControllerSeesAJwtAuthenticationWithTheRolesOfTheToken() throws Exception {
        String token = tokenFor("bob", "bob-password");

        mockMvc.perform(get("/api/me").with(bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("bob"))
                .andExpect(jsonPath("$.authenticationType").value("JwtAuthentication"))
                .andExpect(jsonPath("$.authorities[0]").value("ROLE_ADMIN"))
                .andExpect(jsonPath("$.authorities[1]").value("ROLE_USER"))
                .andExpect(jsonPath("$.tokenId").value((String) JsonPath.read(
                        com.snncoding.security.refresh.TestTokens.payloadJson(token), "$.jti")));
    }

    @Test
    void authenticationPrincipalIsTheUserName() throws Exception {
        mockMvc.perform(get("/api/me/name").with(bearer(tokenFor("erin", "bücher:2026"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("erin"));
    }

    @Test
    void theContextIsBuiltForTheRequestAndKeptOnlyAsARequestAttribute() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/me").with(bearer(tokenFor("alice", "alice-password"))))
                .andReturn();

        SecurityContext context = (SecurityContext) result.getRequest()
                .getAttribute(RequestAttributeSecurityContextRepository.DEFAULT_REQUEST_ATTR_NAME);
        Authentication authentication = context.getAuthentication();
        assertThat(authentication).isInstanceOf(JwtAuthentication.class);
        assertThat(authentication.isAuthenticated()).isTrue();
        // The credentials are the token, never a password.
        assertThat((String) authentication.getCredentials()).startsWith("eyJ");
        // No session: the next request must bring the token again.
        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void afterTheRequestTheThreadForgetsTheUser() throws Exception {
        mockMvc.perform(get("/api/me").with(bearer(tokenFor("alice", "alice-password"))))
                .andExpect(status().isOk());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void theNextRequestWithoutTheTokenIsAnonymousAgain() throws Exception {
        mockMvc.perform(get("/api/me").with(bearer(tokenFor("alice", "alice-password"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theCustomerOfAnOrderComesFromTheToken() throws Exception {
        String token = tokenFor("erin", "bücher:2026");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/orders")
                        .with(bearer(token))
                        .contentType("application/json")
                        // A "customer" field in the body is ignored: the record has none.
                        .content("{\"isbn\":\"978-0-13-468599-1\",\"quantity\":1,\"customer\":\"alice\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customer").value("erin"));
    }
}
