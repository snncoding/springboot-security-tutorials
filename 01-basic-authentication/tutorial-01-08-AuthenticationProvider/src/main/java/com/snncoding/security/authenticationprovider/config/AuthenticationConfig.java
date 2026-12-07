package com.snncoding.security.authenticationprovider.config;

import com.snncoding.security.authenticationprovider.apikey.ApiKeyAuthenticationProvider;
import com.snncoding.security.authenticationprovider.apikey.ApiKeyStore;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * The AuthenticationManagers of the application, built by hand since 01.07.
 * <ul>
 *   <li>the {@link AuthenticationManager} bean, used by the API chain and the JSON login endpoint.
 *       New in 01.08: it has TWO providers, {@link DaoAuthenticationProvider} for user names and passwords and
 *       our {@link ApiKeyAuthenticationProvider} for API keys.</li>
 *   <li>the web chain's own manager ({@link #webAuthenticationManager}): people only, passwords only.
 *       No API key provider: a browser never logs in with a key. It is not a bean, so injecting
 *       {@code AuthenticationManager} stays unambiguous.</li>
 * </ul>
 * <p>
 * The {@link ApiKeyAuthenticationProvider} is deliberately NOT a bean either. A single
 * {@code AuthenticationProvider} bean would make Spring Security's global manager use it instead of the
 * DaoAuthenticationProvider, which is a common surprise (Chapter 10 of the guide).
 */
@Configuration
public class AuthenticationConfig {

    /** The shared manager: every user of the user store, plus every API client. */
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
                                                UserDetailsPasswordService userDetailsPasswordService,
                                                PasswordEncoder passwordEncoder,
                                                AuthenticationEventPublisher authenticationEventPublisher,
                                                ApiKeyStore apiKeyStore) {
        return providerManager(authenticationEventPublisher,
                // Asked first for a user name and a password.
                daoProvider(userDetailsService, userDetailsPasswordService, passwordEncoder),
                // New in 01.08: asked for an API key.
                new ApiKeyAuthenticationProvider(apiKeyStore));
    }

    /** The web chain's manager: the same users, seen through {@link PeopleOnlyUserDetailsService}. */
    static AuthenticationManager webAuthenticationManager(UserDetailsService userDetailsService,
                                                          UserDetailsPasswordService userDetailsPasswordService,
                                                          PasswordEncoder passwordEncoder,
                                                          AuthenticationEventPublisher authenticationEventPublisher) {
        return providerManager(authenticationEventPublisher,
                daoProvider(new PeopleOnlyUserDetailsService(userDetailsService), userDetailsPasswordService,
                        passwordEncoder));
    }

    /**
     * The provider that checks a user name and a password: it loads the user from the UserDetailsService,
     * checks the account flags, then compares the password (01.03 to 01.05).
     */
    private static DaoAuthenticationProvider daoProvider(UserDetailsService userDetailsService,
                                                         UserDetailsPasswordService userDetailsPasswordService,
                                                         PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        // Without this line the provider would create its own DelegatingPasswordEncoder.
        provider.setPasswordEncoder(passwordEncoder);
        // Without this line old hashes are no longer upgraded at login (tutorial 01.04).
        provider.setUserDetailsPasswordService(userDetailsPasswordService);
        return provider;
    }

    /**
     * One ProviderManager that asks the given providers in this order. Every line replaces something Spring
     * Security used to do automatically (01.07); leaving one out silently switches a feature off.
     */
    private static ProviderManager providerManager(AuthenticationEventPublisher authenticationEventPublisher,
                                                   AuthenticationProvider... providers) {
        ProviderManager manager = new ProviderManager(List.of(providers));
        // Without this line there are no success or failure events and the SecurityEventLogger stays silent.
        manager.setAuthenticationEventPublisher(authenticationEventPublisher);
        // The default, written out: after a successful login the credentials are removed from the result.
        manager.setEraseCredentialsAfterAuthentication(true);
        return manager;
    }
}
