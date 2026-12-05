package com.snncoding.security.filterchain;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.06.
 * <p>
 * The users and their BCrypt hashes come from tutorial 01.04. This step looks at the mechanism that
 * carries the password to the server on every request: HTTP Basic. The only configuration change is
 * in {@link com.snncoding.security.filterchain.config.SecurityConfig}: no form login, and a realm name.
 */
@SpringBootApplication
public class FilterChainApplication {

    public static void main(String[] args) {
        SpringApplication.run(FilterChainApplication.class, args);
    }
}
