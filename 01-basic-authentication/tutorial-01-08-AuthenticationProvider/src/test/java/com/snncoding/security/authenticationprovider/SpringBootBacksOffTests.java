package com.snncoding.security.authenticationprovider;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.web.servlet.MockMvc;

import static com.snncoding.security.authenticationprovider.BasicAuth.basic;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Proves that spring.security.user.* is ignored as soon as we declare our own UserDetailsService bean.
 * The properties below would have created the user "ghost" in tutorial 01.02.
 */
@SpringBootTest(properties = {
        "spring.security.user.name=ghost",
        "spring.security.user.password=ghost-password",
        "spring.security.user.roles=ADMIN"})
@AutoConfigureMockMvc
class SpringBootBacksOffTests {

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void theUserFromThePropertiesIsNotCreated() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void theUserFromThePropertiesCannotLogIn() throws Exception {
        mockMvc.perform(get("/api/hello").header(HttpHeaders.AUTHORIZATION, basic("ghost", "ghost-password")))
                .andExpect(status().isUnauthorized());
    }
}
