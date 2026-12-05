package com.snncoding.security.passwordencoder.tools;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * A small tool to create password hashes offline, so that no plain-text password ever has to be
 * written into code or configuration.
 * <p>
 * Active only with the profile {@code encode-password}:
 * <pre>
 * ./mvnw spring-boot:run -Dspring-boot.run.profiles=encode-password -Dspring-boot.run.arguments=bob-password
 * </pre>
 * It prints one line per argument, for example {@code bob-password -> {bcrypt}$2a$10$...}, and stops
 * the application. Every run prints a different hash for the same password, because BCrypt adds a new
 * random salt each time; all of them match the password.
 */
@Component
@Profile("encode-password")
public class EncodePasswordRunner implements ApplicationRunner {

    private final PasswordEncoder passwordEncoder;
    private final ConfigurableApplicationContext context;

    public EncodePasswordRunner(PasswordEncoder passwordEncoder, ConfigurableApplicationContext context) {
        this.passwordEncoder = passwordEncoder;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String raw : args.getNonOptionArgs()) {
            System.out.println(raw + " -> " + passwordEncoder.encode(raw));
        }
        // A tool, not a server: stop once the hashes are printed.
        SpringApplication.exit(context, () -> 0);
    }
}
