package com.snncoding.security.authenticationprovider.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * AUTHENTICATION data: the users of the application, stored as BCrypt hashes (tutorial 01.04).
 * <p>
 * erin's password {@code bücher:2026} contains a colon and a non-ASCII letter (tutorial 01.05).
 * <p>
 * Since 01.06: partner, the technical account of the partner company's nightly report script.
 * It has only the role PARTNER, so it can call /api/partner/** and nothing that needs USER or ADMIN.
 * In production a technical account gets a long random password; here it is readable for the tutorial.
 * Since 01.08 the script uses an API key instead (see {@link ApiKeyConfig}). The password account stays
 * while the script migrates, so both ways work side by side; an exercise removes it.
 * <p>
 * Since 01.07: frank, a locked account. carol (disabled) and frank (locked) show that the
 * AuthenticationManager reports a different exception for each reason a login fails.
 */
@Configuration
public class UserConfig {

    static final String ALICE_HASH = "{bcrypt}$2a$10$vtDKC83ojOJ69XnGyPixOOXS22cMCb6GtHUg5E7cfoH6oZ.pZ7.j.";
    static final String BOB_HASH = "{bcrypt}$2a$10$NUxcyFOiWfVnwZflaNIoX.wCLFyw7qj1XeONs27F8HbC61VT7FKgG";
    static final String CAROL_HASH = "{bcrypt}$2a$10$sjizFoOP8z2cfkE.SrM0XeGl5k1Fo3zkajRyjOF9zrS9IdeCeNS.G";
    // bücher:2026
    static final String ERIN_HASH = "{bcrypt}$2a$10$7HYsdvHVh039bw1ZUzjwnu2T6A3swECtY3xypAXJuIzNBYD4Pf5Ra";
    // partner-password
    static final String PARTNER_HASH = "{bcrypt}$2a$10$xhFoYRpb7sGyyXj0Fc4lU.IAW5zHy7ZgIJLtoBoMrlJyn0laGPflq";
    // frank-password
    static final String FRANK_HASH = "{bcrypt}$2a$10$B0AoWrTCpEnTcg37VDh.MufSYhSowB2wvhYa5ru9Wsyid.KsbVcpq";

    @Bean
    InMemoryUserDetailsManager userDetailsService() {
        // A normal user: may call /api/user/**, gets 403 on /api/admin/**.
        UserDetails alice = User.withUsername("alice").password(ALICE_HASH).roles("USER").build();
        // An administrator.
        UserDetails bob = User.withUsername("bob").password(BOB_HASH).roles("USER", "ADMIN").build();
        // A disabled account: refused before the password is checked.
        UserDetails carol = User.withUsername("carol").password(CAROL_HASH).roles("USER").disabled(true).build();
        // A normal user whose password contains ':' and 'ü'.
        UserDetails erin = User.withUsername("erin").password(ERIN_HASH).roles("USER").build();
        // The partner's script: only the partner area of the API.
        UserDetails partner = User.withUsername("partner").password(PARTNER_HASH).roles("PARTNER").build();
        // Since 01.07: a locked account, for example after too many failed logins (module 12).
        UserDetails frank = User.withUsername("frank").password(FRANK_HASH).roles("USER").accountLocked(true).build();
        return new InMemoryUserDetailsManager(alice, bob, carol, erin, partner, frank);
    }
}
