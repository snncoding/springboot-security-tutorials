package com.snncoding.security.authenticationmanager.inspect;

import com.snncoding.security.authenticationmanager.web.dto.ChainManagerResponse;
import com.snncoding.security.authenticationmanager.web.dto.ManagerResponse;
import jakarta.servlet.Filter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.DirectFieldAccessor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.stereotype.Component;

/**
 * Looks inside the running application and reports which AuthenticationManager each login filter uses.
 * <p>
 * Spring Security does not offer a public getter for this, so the inspector reads the private fields
 * with Spring's {@link DirectFieldAccessor}. That is fine for a learning tool; production code must
 * never depend on private fields of a framework.
 */
@Component
public class AuthenticationManagerInspector {

    private final List<SecurityFilterChain> chains;
    private final AuthenticationManager authenticationManager;

    public AuthenticationManagerInspector(List<SecurityFilterChain> chains,
                                          AuthenticationManager authenticationManager) {
        this.chains = chains;
        this.authenticationManager = authenticationManager;
    }

    /** The AuthenticationManager bean, the one controllers inject. */
    public ManagerResponse bean() {
        return describe(authenticationManager);
    }

    /** For every chain: its login filter and the manager that filter calls. */
    public List<ChainManagerResponse> chains() {
        List<ChainManagerResponse> result = new ArrayList<>();
        for (int i = 0; i < chains.size(); i++) {
            for (Filter filter : chains.get(i).getFilters()) {
                if (filter instanceof BasicAuthenticationFilter || filter instanceof UsernamePasswordAuthenticationFilter) {
                    AuthenticationManager used = (AuthenticationManager)
                            new DirectFieldAccessor(filter).getPropertyValue("authenticationManager");
                    result.add(new ChainManagerResponse(i + 1, filter.getClass().getSimpleName(),
                            used == authenticationManager, describe(used)));
                }
            }
        }
        return result;
    }

    /** "DaoAuthenticationProvider(InMemoryUserDetailsManager)": the provider and the user store it asks. */
    static String describe(AuthenticationProvider provider) {
        String name = provider.getClass().getSimpleName();
        if (provider instanceof DaoAuthenticationProvider) {
            Object users = new DirectFieldAccessor(provider).getPropertyValue("userDetailsService");
            return name + "(" + users.getClass().getSimpleName() + ")";
        }
        return name;
    }

    /** Describes one manager and, if it is a ProviderManager, its providers and its parent. */
    static ManagerResponse describe(AuthenticationManager manager) {
        if (manager == null) {
            return null;
        }
        String id = manager.getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(manager));
        if (!(manager instanceof ProviderManager providerManager)) {
            return new ManagerResponse(id, List.of(), null, null, null);
        }
        DirectFieldAccessor fields = new DirectFieldAccessor(providerManager);
        List<String> providers = providerManager.getProviders().stream()
                .map(AuthenticationManagerInspector::describe)
                .toList();
        Object publisher = fields.getPropertyValue("eventPublisher");
        return new ManagerResponse(id, providers,
                providerManager.isEraseCredentialsAfterAuthentication(),
                publisher == null ? null : publisher.getClass().getSimpleName(),
                describe((AuthenticationManager) fields.getPropertyValue("parent")));
    }
}
