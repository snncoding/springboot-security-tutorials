package com.snncoding.security.passwordencoder.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * AUTHENTICATION data: the users of the application, now with hashed passwords.
 * <p>
 * Only BCrypt hashes are stored here. The plain-text passwords (alice-password, bob-password, ...)
 * appear nowhere in the code, the jar or memory. The hashes were created once, offline, with
 * {@code ./mvnw spring-boot:run -Dspring-boot.run.profiles=encode-password
 * -Dspring-boot.run.arguments=bob-password} (see {@code tools/EncodePasswordRunner}).
 * <p>
 * dave is a user migrated from an old system: his password is still stored as {@code {noop}}.
 * On his first successful login Spring Security re-encodes it with BCrypt and saves the new hash
 * through {@link InMemoryUserDetailsManager#updatePassword}. That is the password upgrade.
 */
@Configuration
public class UserConfig {

    // BCrypt hashes: "{bcrypt}" names the encoder, "$2a$" the BCrypt version, "10$" the cost factor
    // (2^10 rounds), then 22 characters of random salt and 31 characters of hash.
    static final String ALICE_HASH = "{bcrypt}$2a$10$vtDKC83ojOJ69XnGyPixOOXS22cMCb6GtHUg5E7cfoH6oZ.pZ7.j.";
    static final String BOB_HASH = "{bcrypt}$2a$10$NUxcyFOiWfVnwZflaNIoX.wCLFyw7qj1XeONs27F8HbC61VT7FKgG";
    static final String CAROL_HASH = "{bcrypt}$2a$10$sjizFoOP8z2cfkE.SrM0XeGl5k1Fo3zkajRyjOF9zrS9IdeCeNS.G";

    @Bean
    InMemoryUserDetailsManager userDetailsService() {
        // A normal user: may call /api/user/**, gets 403 on /api/admin/**.
        UserDetails alice = User.withUsername("alice")
                .password(ALICE_HASH)
                .roles("USER")
                .build();

        // An administrator.
        UserDetails bob = User.withUsername("bob")
                .password(BOB_HASH)
                .roles("USER", "ADMIN")
                .build();

        // A disabled account, as in 01.03: the flags are checked before the password.
        UserDetails carol = User.withUsername("carol")
                .password(CAROL_HASH)
                .roles("USER")
                .disabled(true)
                .build();

        // A legacy account: plain text, marked {noop}. Upgraded to {bcrypt} on the first good login.
        UserDetails dave = User.withUsername("dave")
                .password("{noop}dave-password")
                .roles("USER")
                .build();

        return new InMemoryUserDetailsManager(alice, bob, carol, dave);
    }
}
