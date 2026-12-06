package com.snncoding.security.authenticationmanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.07.
 * <p>
 * The two filter chains of tutorial 01.06 stay. New in this step: the AuthenticationManagers are built by us
 * ({@link com.snncoding.security.authenticationmanager.config.AuthenticationConfig}): a bean for the API chain,
 * a people-only manager for the web chain, and a JSON login endpoint that calls the bean directly
 * ({@link com.snncoding.security.authenticationmanager.web.LoginController}), and an admin endpoint that
 * shows which manager each login filter calls.
 */
@SpringBootApplication
public class AuthenticationManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthenticationManagerApplication.class, args);
    }
}
