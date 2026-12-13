package com.snncoding.security.formlogin.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.snncoding.security.formlogin.WebTestSupport;
import com.snncoding.security.formlogin.security.JpaUserDetailsService;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 02.08 Database Authentication: JpaUserDetailsService translates rows into UserDetails, and the login form
 * checks passwords against the database.
 */
class JpaUserDetailsServiceTests extends WebTestSupport {

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private UserAccountRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void ourServiceIsTheOneSpringSecurityUses() {
        assertThat(userDetailsService).isInstanceOf(JpaUserDetailsService.class);
        assertThat(userDetailsService).isInstanceOf(UserDetailsPasswordService.class);
    }

    @Test
    void aRowBecomesUserDetails() {
        UserDetails bob = userDetailsService.loadUserByUsername("bob");

        assertThat(bob.getUsername()).isEqualTo("bob");
        assertThat(bob.getPassword()).startsWith("{bcrypt}");
        assertThat(bob.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
        assertThat(bob.isEnabled()).isTrue();
        assertThat(bob.isAccountNonLocked()).isTrue();
    }

    @Test
    void theAccountFlagsAreTranslated() {
        assertThat(userDetailsService.loadUserByUsername("carol").isEnabled()).as("disabled").isFalse();
        assertThat(userDetailsService.loadUserByUsername("frank").isAccountNonLocked()).as("locked").isFalse();
        assertThat(userDetailsService.loadUserByUsername("gina").isEnabled()).as("not verified").isFalse();
    }

    @Test
    void anUnknownUserThrows() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void userNamesAreCaseSensitive() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("Alice"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void aPasswordChangedInTheDatabaseWorksAtOnce() throws Exception {
        users.findByUsername("erin").orElseThrow().changePassword(passwordEncoder.encode("a-new-erin-password"));
        users.flush();

        assertThat(formLogin("erin", "bücher:2026", null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/login?error");
        assertThat(formLogin("erin", "a-new-erin-password", null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/account");
    }

    @Test
    void anOldHashIsUpgradedAtLogin() throws Exception {
        // An account imported in an old format (01.04): the {noop} prefix tells the DelegatingPasswordEncoder.
        jdbc.update("update app_user set password = ? where username = 'dave'",
                "{noop}dave-password");

        MockHttpSession session = loginSession("dave", "dave-password");

        assertThat(session).isNotNull();
        assertThat(users.findByUsername("dave").orElseThrow().getPassword()).startsWith("{bcrypt}");
    }

    @Test
    void erinsPasswordWithColonAndUmlautStillWorks() throws Exception {
        assertThat(formLogin("erin", "bücher:2026", null, false).getResponse().getRedirectedUrl())
                .isEqualTo("/account");
    }
}
