package com.snncoding.security.jwt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Tutorial 03.01 - JWT Authentication: module 03 of the series in one application.
 * <p>
 * The bookshop's API for the mobile app and the single-page application: a client logs in once with
 * {@code POST /api/auth/login}, receives a signed access token (a JWT), and sends it in the
 * {@code Authorization: Bearer ...} header of every following request. No session, no cookie.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class JwtAuthenticationApplication {

    public static void main(String[] args) {
        SpringApplication.run(JwtAuthenticationApplication.class, args);
    }
}
