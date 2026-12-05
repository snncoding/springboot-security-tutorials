package com.snncoding.security.httpbasic;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.05.
 * <p>
 * The users and their BCrypt hashes come from tutorial 01.04. This step looks at the mechanism that
 * carries the password to the server on every request: HTTP Basic. The only configuration change is
 * in {@link com.snncoding.security.httpbasic.config.SecurityConfig}: no form login, and a realm name.
 */
@SpringBootApplication
public class HttpBasicApplication {

    public static void main(String[] args) {
        SpringApplication.run(HttpBasicApplication.class, args);
    }
}
