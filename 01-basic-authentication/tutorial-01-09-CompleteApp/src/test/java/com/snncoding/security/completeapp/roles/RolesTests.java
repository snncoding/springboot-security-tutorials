package com.snncoding.security.completeapp.roles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * New in 01.09: roles, authorities and the three rules hasRole, hasAnyRole and hasAuthority.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RolesTests {

    @Autowired
    private MockMvc mockMvc;

    // ---------- hasAnyRole('SUPPORT', 'ADMIN') ----------

    @Test
    void supportStaffReadTickets() throws Exception {
        mockMvc.perform(get("/api/support/tickets").with(httpBasic("dave", "dave-password")))
                .andExpect(status().isOk());
    }

    @Test
    void administratorsReadTicketsToo() throws Exception {
        mockMvc.perform(get("/api/support/tickets").with(httpBasic("bob", "bob-password")))
                .andExpect(status().isOk());
    }

    @Test
    void customersDoNot() throws Exception {
        mockMvc.perform(get("/api/support/tickets").with(httpBasic("alice", "alice-password")))
                .andExpect(status().isForbidden());
    }

    @Test
    void supportIsNotAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/report").with(httpBasic("dave", "dave-password")))
                .andExpect(status().isForbidden());
    }

    // ---------- hasAuthority('REPORT_EXPORT') ----------

    @Test
    void bobHoldsTheExportAuthority() throws Exception {
        mockMvc.perform(get("/api/reports/export").with(httpBasic("bob", "bob-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Order export for bob: 42 orders, CSV ready."));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void beingAdminIsNotEnoughForAnAuthorityRule() throws Exception {
        // ROLE_ADMIN is not REPORT_EXPORT. Roles and authorities are compared as plain strings.
        mockMvc.perform(get("/api/reports/export")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "REPORT_EXPORT")
    void theAuthorityAloneIsEnough() throws Exception {
        mockMvc.perform(get("/api/reports/export")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void anAuthorityWithoutThePrefixIsNoRole() throws Exception {
        // authorities("ADMIN") is NOT roles("ADMIN"): hasRole('ADMIN') looks for ROLE_ADMIN.
        mockMvc.perform(get("/api/admin/report")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = "ROLE_ADMIN")
    void theFullRoleNameAsAnAuthorityIsTheSameAsTheRole() throws Exception {
        mockMvc.perform(get("/api/admin/report")).andExpect(status().isOk());
    }

    // ---------- the builder and the rule ----------

    @Test
    void rolesAddThePrefix() {
        UserDetails user = User.withUsername("x").password("{noop}x").roles("SUPPORT").build();
        assertThat(AuthorityUtils.authorityListToSet(user.getAuthorities())).containsExactly("ROLE_SUPPORT");
    }

    @Test
    void rolesAndAuthoritiesReplaceEachOther() {
        // The last call wins: the roles are gone.
        UserDetails user = User.withUsername("x").password("{noop}x")
                .roles("USER", "ADMIN")
                .authorities("REPORT_EXPORT")
                .build();
        assertThat(AuthorityUtils.authorityListToSet(user.getAuthorities())).containsExactly("REPORT_EXPORT");
    }

    @Test
    void hasRoleRefusesThePrefix() {
        // hasRole("ROLE_ADMIN") would look for ROLE_ROLE_ADMIN. Spring Security stops it at startup.
        assertThatIllegalArgumentException().isThrownBy(() -> AuthorityAuthorizationManager.hasRole("ROLE_ADMIN"));
    }
}
