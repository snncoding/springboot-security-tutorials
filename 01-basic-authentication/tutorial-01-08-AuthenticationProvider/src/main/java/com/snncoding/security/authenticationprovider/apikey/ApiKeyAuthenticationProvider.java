package com.snncoding.security.authenticationprovider.apikey;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;

/**
 * New in 01.08: our own {@link AuthenticationProvider}. It checks API keys.
 * <p>
 * A provider answers two questions for the {@code ProviderManager}:
 * <ol>
 *   <li>{@link #supports(Class)}: "can you check this kind of Authentication at all?" Here: only an
 *       {@link ApiKeyAuthenticationToken}. A user name and password ({@code UsernamePasswordAuthenticationToken})
 *       is never shown to this provider.</li>
 *   <li>{@link #authenticate(Authentication)}: "is it valid?" There are three possible answers:
 *     <ul>
 *       <li>an authenticated token: yes, and this is who the caller is;</li>
 *       <li>an {@link AuthenticationException}: no, and this is why;</li>
 *       <li>{@code null}: "I cannot decide this one". The ProviderManager then asks the next provider.</li>
 *     </ul>
 *   </li>
 * </ol>
 * Our keys start with {@code bks_} (Bookshop key). A key in another format was not issued by us, so the
 * provider returns null instead of calling it wrong: another provider might know it.
 */
public class ApiKeyAuthenticationProvider implements AuthenticationProvider {

    /** The prefix of every key this provider issues. */
    public static final String KEY_PREFIX = "bks_";

    private static final Logger log = LoggerFactory.getLogger(ApiKeyAuthenticationProvider.class);

    private final ApiKeyStore apiKeyStore;

    public ApiKeyAuthenticationProvider(ApiKeyStore apiKeyStore) {
        this.apiKeyStore = apiKeyStore;
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return ApiKeyAuthenticationToken.class.isAssignableFrom(authentication);
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String key = (String) authentication.getCredentials();

        // 1. Not one of our keys: abstain, so that the next provider can try.
        if (key == null || !key.startsWith(KEY_PREFIX)) {
            log.debug("Not a Bookshop key, abstaining: {}", authentication.getName());
            return null;
        }

        // 2. Look the key up. Unknown: the same exception as a wrong password.
        ApiClient client = apiKeyStore.findByKey(key)
                .orElseThrow(() -> new BadCredentialsException("Unknown API key"));

        // 3. Known, but withdrawn: the key's "account status", like a disabled user.
        if (client.revoked()) {
            throw new DisabledException("API key of " + client.clientId() + " was revoked");
        }

        // 4. Valid: a NEW token that says who the caller is. No key inside.
        List<GrantedAuthority> authorities = AuthorityUtils.createAuthorityList(
                client.roles().stream().map(role -> "ROLE_" + role).toList());
        ApiKeyAuthenticationToken result = ApiKeyAuthenticationToken.authenticated(client.clientId(), authorities);
        result.setDetails(authentication.getDetails());
        return result;
    }

    /** The store this provider reads. Used by the inspector. */
    public ApiKeyStore getApiKeyStore() {
        return apiKeyStore;
    }
}
