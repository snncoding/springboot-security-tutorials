package com.snncoding.security.authenticationprovider.chains;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static com.snncoding.security.authenticationprovider.BasicAuth.alice;
import static com.snncoding.security.authenticationprovider.BasicAuth.bob;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Two SecurityFilterChains: which chain serves which request, and what each one does differently.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FilterChainTests {

    private static final String CHALLENGE = "Basic realm=\"Bookshop API\", charset=\"UTF-8\"";
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mockMvc;

    /** Injected sorted by @Order: the order in which FilterChainProxy asks the chains. */
    @Autowired
    private List<SecurityFilterChain> chains;

    // ---- The chains themselves -------------------------------------------------------------

    @Test
    void thereAreTwoChainsAndTheApiChainComesFirst() {
        assertThat(chains).hasSize(2);
        assertThat(matcherOf(chains.get(0))).contains("/api/**");
        assertThat(matcherOf(chains.get(1))).isEqualTo("any request");
    }

    @Test
    void theApiChainHasHttpBasicButNoFormLogin() {
        assertThat(chains.get(0).getFilters())
                .hasAtLeastOneElementOfType(BasicAuthenticationFilter.class)
                .doesNotHaveAnyElementsOfTypes(UsernamePasswordAuthenticationFilter.class);
    }

    @Test
    void theWebChainHasFormLoginButNoHttpBasic() {
        assertThat(chains.get(1).getFilters())
                .hasAtLeastOneElementOfType(UsernamePasswordAuthenticationFilter.class)
                .doesNotHaveAnyElementsOfTypes(BasicAuthenticationFilter.class);
    }

    @Test
    void bobCanListTheChains() throws Exception {
        mockMvc.perform(get("/api/admin/filter-chains").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].matcher").value(containsString("/api/**")))
                .andExpect(jsonPath("$[0].filters").value(org.hamcrest.Matchers.hasItem("BasicAuthenticationFilter")))
                .andExpect(jsonPath("$[1].matcher").value("any request"))
                .andExpect(jsonPath("$[1].filters").value(org.hamcrest.Matchers.hasItem("UsernamePasswordAuthenticationFilter")));
    }

    @Test
    void aliceMayNotListTheChains() throws Exception {
        mockMvc.perform(get("/api/admin/filter-chains").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isForbidden());
    }

    // ---- Which chain answers -------------------------------------------------------------

    @Test
    void apiRequestsGetTheChallengeEvenFromABrowser() throws Exception {
        mockMvc.perform(get("/api/hello").accept(MediaType.TEXT_HTML))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE));
    }

    @Test
    void webPagesRedirectToTheLoginPage() throws Exception {
        mockMvc.perform(get("/account"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"))
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    void theHomePageIsPublic() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Welcome to the bookshop")));
    }

    @Test
    void theWebChainIgnoresHttpBasic() throws Exception {
        // The web chain has no BasicAuthenticationFilter: the header is not even looked at.
        mockMvc.perform(get("/account").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }

    // ---- Sessions: one chain keeps them, the other does not ------------------------------

    @Test
    void aFormLoginOpensTheAccountPage() throws Exception {
        MockHttpSession session = formLogin("alice", "alice-password");

        mockMvc.perform(get("/account").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string("Your account, alice."));
    }

    @Test
    void theApiIgnoresTheWebSession() throws Exception {
        MockHttpSession session = formLogin("alice", "alice-password");

        // The same session that opens /account means nothing to the stateless API chain.
        mockMvc.perform(get("/api/hello").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE));
    }

    @Test
    void onlyTheWebChainCreatesSessions() throws Exception {
        MvcResult web = mockMvc.perform(get("/account")).andExpect(status().isFound()).andReturn();
        MvcResult api = mockMvc.perform(get("/api/hello")).andExpect(status().isUnauthorized()).andReturn();

        // The web chain saves the rejected request for after the login (request cache).
        assertThat(web.getRequest().getSession(false)).isNotNull();
        assertThat(api.getRequest().getSession(false)).isNull();
    }

    /** Logs in through the generated login page, CSRF token included, and returns the session. */
    private MockHttpSession formLogin(String username, String password) throws Exception {
        MvcResult loginPage = mockMvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) loginPage.getRequest().getSession(false);
        Matcher token = CSRF.matcher(loginPage.getResponse().getContentAsString());
        assertThat(token.find()).as("CSRF token on the login page").isTrue();

        mockMvc.perform(post("/login").session(session)
                        .param("username", username)
                        .param("password", password)
                        .param("_csrf", token.group(1)))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/"));
        return session;
    }

    private static String matcherOf(SecurityFilterChain chain) {
        return ((DefaultSecurityFilterChain) chain).getRequestMatcher().toString();
    }
}
