package com.snncoding.security.authenticationmanager.manager;

import com.snncoding.security.authenticationmanager.inspect.AuthenticationManagerInspector;
import com.snncoding.security.authenticationmanager.web.dto.ChainManagerResponse;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static com.snncoding.security.authenticationmanager.BasicAuth.alice;
import static com.snncoding.security.authenticationmanager.BasicAuth.bob;
import static com.snncoding.security.authenticationmanager.BasicAuth.partner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Which AuthenticationManager answers where: the bean for the API chain and the login endpoint,
 * a people-only manager for the web chain.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ManagerPerChainTests {

    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired
    private ApplicationContext context;

    @Autowired
    private AuthenticationManagerInspector inspector;

    @Autowired
    private MockMvc mockMvc;

    // ---- The managers themselves -----------------------------------------------------------

    @Test
    void thereIsExactlyOneAuthenticationManagerBean() {
        // The web chain's manager is not a bean, so injecting AuthenticationManager stays unambiguous.
        assertThat(context.getBeansOfType(AuthenticationManager.class)).hasSize(1);
    }

    @Test
    void theApiChainUsesTheBean() {
        ChainManagerResponse api = inspector.chains().get(0);

        assertThat(api.filter()).isEqualTo("BasicAuthenticationFilter");
        assertThat(api.sameAsBean()).isTrue();
        assertThat(api.manager().providers()).containsExactly("DaoAuthenticationProvider(InMemoryUserDetailsManager)");
    }

    @Test
    void theWebChainHasAManagerOfItsOwn() {
        ChainManagerResponse web = inspector.chains().get(1);

        assertThat(web.filter()).isEqualTo("UsernamePasswordAuthenticationFilter");
        assertThat(web.sameAsBean()).isFalse();
        assertThat(web.manager().id()).isNotEqualTo(inspector.bean().id());
        assertThat(web.manager().providers()).containsExactly("DaoAuthenticationProvider(PeopleOnlyUserDetailsService)");
    }

    @Test
    void neitherManagerHasAParentAndBothPublishEvents() {
        List<ChainManagerResponse> chains = inspector.chains();

        assertThat(chains).allSatisfy(chain -> {
            assertThat(chain.manager().parent()).isNull();
            assertThat(chain.manager().eventPublisher()).isEqualTo("DefaultAuthenticationEventPublisher");
            assertThat(chain.manager().eraseCredentials()).isTrue();
        });
    }

    @Test
    void bobCanSeeTheManagers() throws Exception {
        mockMvc.perform(get("/api/admin/authentication-manager").header(HttpHeaders.AUTHORIZATION, bob()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bean.providers[0]").value("DaoAuthenticationProvider(InMemoryUserDetailsManager)"))
                .andExpect(jsonPath("$.chains.length()").value(2))
                .andExpect(jsonPath("$.chains[0].sameAsBean").value(true))
                .andExpect(jsonPath("$.chains[1].sameAsBean").value(false));
    }

    @Test
    void aliceMayNotSeeTheManagers() throws Exception {
        mockMvc.perform(get("/api/admin/authentication-manager").header(HttpHeaders.AUTHORIZATION, alice()))
                .andExpect(status().isForbidden());
    }

    // ---- The partner: API yes, login page no ------------------------------------------------

    @Test
    void thePartnerCannotUseTheLoginPage() throws Exception {
        formLogin("partner", "partner-password")
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void thePartnerStillUsesTheApiWithBasic() throws Exception {
        mockMvc.perform(get("/api/partner/report").header(HttpHeaders.AUTHORIZATION, partner()))
                .andExpect(status().isOk());
    }

    @Test
    void thePartnerStillPassesTheJsonLogin() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"partner\",\"password\":\"partner-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("partner"));
    }

    @Test
    void peopleStillUseTheLoginPage() throws Exception {
        formLogin("alice", "alice-password")
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/"));
        formLogin("bob", "bob-password")
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/"));
    }

    /** Posts the generated login form, CSRF token included. */
    private ResultActions formLogin(String username, String password) throws Exception {
        MvcResult loginPage = mockMvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) loginPage.getRequest().getSession(false);
        Matcher token = CSRF.matcher(loginPage.getResponse().getContentAsString());
        assertThat(token.find()).as("CSRF token on the login page").isTrue();
        return mockMvc.perform(post("/login").session(session)
                .param("username", username)
                .param("password", password)
                .param("_csrf", token.group(1)));
    }
}
