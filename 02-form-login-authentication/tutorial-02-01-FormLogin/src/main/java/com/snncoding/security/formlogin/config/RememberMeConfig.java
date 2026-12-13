package com.snncoding.security.formlogin.config;

import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

/**
 * 02.06 Remember Me: where remembered browsers are stored.
 * <p>
 * With a {@link PersistentTokenRepository}, Spring Security uses the "persistent token" approach: the
 * remember-me cookie holds a random series and a random token, and the database holds the same pair.
 * Every use replaces the token, logout deletes the rows, and a stolen cookie that is used after the real
 * browser is detected (CookieTheftException).
 * <p>
 * The table {@code persistent_logins} is created by Flyway (V3). {@code setCreateTableOnStartup} stays false.
 */
@Configuration
public class RememberMeConfig {

    @Bean
    PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
        JdbcTokenRepositoryImpl repository = new JdbcTokenRepositoryImpl();
        repository.setDataSource(dataSource);
        return repository;
    }
}
