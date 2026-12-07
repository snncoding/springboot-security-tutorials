package com.snncoding.security.authenticationprovider;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of tutorial 01.08.
 * <p>
 * The two filter chains of 01.06 and the hand-built AuthenticationManagers of 01.07 stay. New in this step:
 * an {@link org.springframework.security.authentication.AuthenticationProvider} of our own,
 * {@link com.snncoding.security.authenticationprovider.apikey.ApiKeyAuthenticationProvider}. It checks the
 * API key the partner's report script sends in the {@code X-API-Key} header, and the API chain's
 * {@code ProviderManager} now asks it next to Spring's {@code DaoAuthenticationProvider}.
 */
@SpringBootApplication
public class AuthenticationProviderApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthenticationProviderApplication.class, args);
    }
}
