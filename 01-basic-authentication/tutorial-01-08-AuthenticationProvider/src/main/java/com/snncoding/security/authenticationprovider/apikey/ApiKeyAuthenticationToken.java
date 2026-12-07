package com.snncoding.security.authenticationprovider.apikey;

import java.util.Collection;
import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

/**
 * New in 01.08: the Authentication object for an API key, in its two states.
 * <p>
 * <b>Before</b> the check ({@link #unauthenticated(String)}): the "question" the filter hands to the
 * AuthenticationManager. The key is the credential. The principal is only a masked form of the key, because
 * the principal's name ends up in logs and events and the key itself must never be logged.
 * <p>
 * <b>After</b> the check ({@link #authenticated(String, Collection)}): the "answer" the provider returns.
 * The principal is the client the key belongs to, the authorities are its roles, and the key is gone.
 * <p>
 * The same idea as {@code UsernamePasswordAuthenticationToken}, which carries a user name and a password.
 * The class of the token is what a ProviderManager uses to find the provider that can check it.
 */
public class ApiKeyAuthenticationToken extends AbstractAuthenticationToken {

    private final String principal;
    private String key;

    private ApiKeyAuthenticationToken(String principal, String key,
                                      Collection<? extends GrantedAuthority> authorities, boolean authenticated) {
        super(authorities);
        this.principal = principal;
        this.key = key;
        super.setAuthenticated(authenticated);
    }

    /** The question: "is this key valid?" isAuthenticated() is false. */
    public static ApiKeyAuthenticationToken unauthenticated(String key) {
        return new ApiKeyAuthenticationToken(mask(key), key, List.of(), false);
    }

    /** The answer: the key belongs to this client, which has these authorities. No credentials. */
    public static ApiKeyAuthenticationToken authenticated(String clientId,
                                                          Collection<? extends GrantedAuthority> authorities) {
        return new ApiKeyAuthenticationToken(clientId, null, authorities, true);
    }

    /** The raw key before the check, null after it. */
    @Override
    public Object getCredentials() {
        return key;
    }

    /** The masked key before the check, the client id after it. getName() returns the same text. */
    @Override
    public Object getPrincipal() {
        return principal;
    }

    /** Only the provider may say "authenticated", by creating a new token with {@link #authenticated}. */
    @Override
    public void setAuthenticated(boolean authenticated) {
        if (authenticated) {
            throw new IllegalArgumentException("Use ApiKeyAuthenticationToken.authenticated(...) instead");
        }
        super.setAuthenticated(false);
    }

    /** Called by the ProviderManager after a successful check (01.07): the key is removed. */
    @Override
    public void eraseCredentials() {
        super.eraseCredentials();
        this.key = null;
    }

    /** "bks_...0036": enough to recognise a key in a log, too little to use it. */
    static String mask(String key) {
        if (key == null || key.length() < 12) {
            return "****";
        }
        return key.substring(0, 4) + "..." + key.substring(key.length() - 4);
    }
}
