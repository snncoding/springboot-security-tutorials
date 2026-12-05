package com.snncoding.security.passwordencoder;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.04.
 * <p>
 * The users are the same as in tutorial 01.03, but their passwords are no longer stored as plain text.
 * {@link com.snncoding.security.passwordencoder.config.UserConfig} stores BCrypt hashes, and the
 * {@code PasswordEncoder} bean in {@link com.snncoding.security.passwordencoder.config.PasswordConfig}
 * checks every login against them.
 */
@SpringBootApplication
public class PasswordEncoderApplication {

    public static void main(String[] args) {
        SpringApplication.run(PasswordEncoderApplication.class, args);
    }
}
