package com.snncoding.security.formlogin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Tutorial 02.01 - Form Login: module 02 of the series in one application.
 * <p>
 * The bookshop's website for people: a login page of our own, what happens after a successful and a failed
 * login, logout, remember-me, users in a database, registration, account verification, password reset, and the
 * CSRF token in every form.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class FormLoginApplication {

    public static void main(String[] args) {
        SpringApplication.run(FormLoginApplication.class, args);
    }
}
