package com.snncoding.security.inmemory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.03.
 * <p>
 * The users of the application are no longer described by {@code spring.security.user.*}.
 * They are defined in code, in {@link com.snncoding.security.inmemory.config.UserConfig},
 * and stored by an {@code InMemoryUserDetailsManager} bean.
 */
@SpringBootApplication
public class InMemoryUserDetailsManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(InMemoryUserDetailsManagerApplication.class, args);
    }
}
