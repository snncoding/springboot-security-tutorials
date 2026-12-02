package com.snncoding.security.defaultsecurity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.01.
 * <p>
 * Notice what is missing: there is no security configuration class at all.
 * Having spring-boot-starter-security on the classpath is enough for Spring Boot
 * to secure every endpoint of this application.
 */
@SpringBootApplication
public class DefaultSecurityApplication {

    public static void main(String[] args) {
        SpringApplication.run(DefaultSecurityApplication.class, args);
    }
}
