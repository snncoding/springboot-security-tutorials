package com.snncoding.security.authenticationprovider.manager;

import com.snncoding.security.authenticationprovider.apikey.ApiKeyAuthenticationProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The AuthenticationManager contract, called directly, without HTTP:
 * an unauthenticated token goes in, an authenticated token or an AuthenticationException comes out.
 */
@SpringBootTest
class AuthenticationManagerTests {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Test
    void theBeanIsAProviderManagerWithDaoThenApiKeyProvider() {
        // New in 01.08: two providers, asked in the order of the list.
        assertThat(authenticationManager).isInstanceOf(ProviderManager.class);
        assertThat(((ProviderManager) authenticationManager).getProviders())
                .hasExactlyElementsOfTypes(DaoAuthenticationProvider.class, ApiKeyAuthenticationProvider.class);
    }

    @Test
    void theQuestionIsAnUnauthenticatedToken() {
        Authentication attempt = UsernamePasswordAuthenticationToken.unauthenticated("alice", "alice-password");

        assertThat(attempt.isAuthenticated()).isFalse();
        assertThat(attempt.getAuthorities()).isEmpty();
    }

    @Test
    void correctCredentialsReturnANewAuthenticatedToken() {
        Authentication attempt = UsernamePasswordAuthenticationToken.unauthenticated("alice", "alice-password");

        Authentication result = authenticationManager.authenticate(attempt);

        assertThat(result).isNotSameAs(attempt);
        assertThat(result.isAuthenticated()).isTrue();
        assertThat(result.getName()).isEqualTo("alice");
        assertThat(result.getAuthorities()).extracting(Object::toString)
                .anySatisfy(authority -> assertThat(authority).isEqualTo("ROLE_USER"));
        // The question itself is unchanged: it never becomes "authenticated".
        assertThat(attempt.isAuthenticated()).isFalse();
    }

    @Test
    void thePasswordIsErasedFromTheResult() {
        Authentication result = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("alice", "alice-password"));

        assertThat(result.getCredentials()).isNull();
    }

    @Test
    void thePrincipalIsTheStoredUserNotTheTypedName() {
        Authentication result = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("ALICE", "alice-password"));

        assertThat(result.getName()).isEqualTo("alice");
    }

    @Test
    void aWrongPasswordIsBadCredentials() {
        assertThatThrownBy(() -> authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("alice", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void anUnknownUserIsAlsoBadCredentials() {
        // UsernameNotFoundException is hidden: the caller cannot tell "no such user" from "wrong password".
        assertThatThrownBy(() -> authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("mallory", "secret")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void aDisabledAccountIsDisabledException() {
        assertThatThrownBy(() -> authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("carol", "carol-password")))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    void aLockedAccountIsLockedException() {
        assertThatThrownBy(() -> authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("frank", "frank-password")))
                .isInstanceOf(LockedException.class);
    }

    @Test
    void theAccountFlagsAreCheckedBeforeThePassword() {
        // A WRONG password for frank still says "locked": the flags are checked first.
        assertThatThrownBy(() -> authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("frank", "wrong")))
                .isInstanceOf(LockedException.class);
    }

    @Test
    void aTokenTypeNoProviderSupportsIsProviderNotFound() {
        // DaoAuthenticationProvider only supports UsernamePasswordAuthenticationToken.
        assertThatThrownBy(() -> authenticationManager.authenticate(new TestingAuthenticationToken("alice", "x")))
                .isInstanceOf(ProviderNotFoundException.class);
    }
}
