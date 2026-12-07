package com.snncoding.security.authenticationprovider.events;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;

/**
 * Makes the AuthorizationFilter publish an {@code AuthorizationDeniedEvent} for every denied request.
 * <p>
 * Without this bean, authorization decisions are not published as events at all.
 * Authentication events need no extra bean: Spring Boot already registers a publisher for them.
 */
@Configuration
public class SecurityEventsConfig {

    @Bean
    AuthorizationEventPublisher authorizationEventPublisher(ApplicationEventPublisher publisher) {
        return new SpringAuthorizationEventPublisher(publisher);
    }
}
