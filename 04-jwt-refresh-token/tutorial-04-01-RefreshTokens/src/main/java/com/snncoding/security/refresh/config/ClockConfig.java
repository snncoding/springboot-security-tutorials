package com.snncoding.security.refresh.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 03.08 Expiration: the one clock of the application.
 * <p>
 * The token service writes {@code iat} and {@code exp} with it, and the validator compares {@code exp} with it.
 * A bean, so the tests can move time forward and watch a token expire without waiting 15 minutes.
 */
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
