package com.snncoding.security.completeapp.config;

import com.snncoding.security.completeapp.security.Roles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * AUTHENTICATION data: the users of the application, stored as BCrypt hashes (tutorial 01.04).
 * <p>
 * erin's password {@code bücher:2026} contains a colon and a non-ASCII letter (tutorial 01.05).
 * partner is the technical account of the partner's script (01.06); since 01.08 the script uses an API key
 * instead ({@link ApiKeyConfig}). carol is disabled, frank is locked (01.07).
 * <p>
 * New in 01.09:
 * <ul>
 *   <li>dave, of the support team, with the role SUPPORT;</li>
 *   <li>bob gets an authority that is not a role, {@code REPORT_EXPORT}. {@code roles(...)} and
 *       {@code authorities(...)} REPLACE each other on the builder, so bob's roles are written as authorities
 *       with their {@code ROLE_} prefix, next to the plain authority.</li>
 * </ul>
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
    // dave-password (new in 01.09)
    static final String DAVE_HASH = "{bcrypt}$2a$10$Ne81gyIN5aF4nXuwbBqR6OWWbPXFg/5NVyaZ.MMTjeqJUav3/dcQC";

    @Bean
    InMemoryUserDetailsManager userDetailsService() {
        // A customer: may call /api/user/**, gets 403 on /api/admin/**.
        UserDetails alice = User.withUsername("alice").password(ALICE_HASH).roles(Roles.USER).build();
        // The administrator. New in 01.09: also the authority REPORT_EXPORT, which is not a role.
        UserDetails bob = User.withUsername("bob").password(BOB_HASH)
                .authorities(Roles.ROLE_PREFIX + Roles.USER, Roles.ROLE_PREFIX + Roles.ADMIN, Roles.REPORT_EXPORT)
                .build();
        // A disabled account: refused before the password is checked.
        UserDetails carol = User.withUsername("carol").password(CAROL_HASH).roles(Roles.USER).disabled(true).build();
        // A customer whose password contains ':' and 'ü'.
        UserDetails erin = User.withUsername("erin").password(ERIN_HASH).roles(Roles.USER).build();
        // The partner's technical account: only the partner area of the API.
        UserDetails partner = User.withUsername("partner").password(PARTNER_HASH).roles(Roles.PARTNER).build();
        // A locked account, for example after too many failed logins (module 12).
        UserDetails frank = User.withUsername("frank").password(FRANK_HASH).roles(Roles.USER).accountLocked(true)
                .build();
        // New in 01.09: the support team. Reads tickets; neither a customer nor an administrator.
        UserDetails dave = User.withUsername("dave").password(DAVE_HASH).roles(Roles.SUPPORT).build();
        return new InMemoryUserDetailsManager(alice, bob, carol, erin, partner, frank, dave);
    }
}
