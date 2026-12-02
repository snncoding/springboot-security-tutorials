package com.snncoding.security.authnvsauthz;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.02.
 * <p>
 * The application separates the two questions of security:
 * authentication ("who are you?", failure = 401) and
 * authorization ("what may you do?", failure = 403).
 */
@SpringBootApplication
public class AuthenticationVsAuthorizationApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthenticationVsAuthorizationApplication.class, args);
    }
}
