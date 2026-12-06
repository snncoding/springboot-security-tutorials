package com.snncoding.security.authenticationmanager.config;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * New in 01.07: the user store as the web chain sees it. People only, no technical accounts.
 * <p>
 * It asks the real user store and then hides every account with the role PARTNER, as if it did not exist.
 * The web chain's AuthenticationManager uses this view, so the partner's script account cannot log in
 * through the login page, while the API chain still accepts it.
 * <p>
 * Deliberately not a bean: with a second UserDetailsService bean, Spring Security could no longer
 * tell which one to use by default.
 */
public class PeopleOnlyUserDetailsService implements UserDetailsService {

    static final String TECHNICAL_ROLE = "ROLE_PARTNER";

    private final UserDetailsService users;

    public PeopleOnlyUserDetailsService(UserDetailsService users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserDetails user = users.loadUserByUsername(username);
        boolean technical = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(TECHNICAL_ROLE::equals);
        if (technical) {
            // Same exception as an unknown user: the login page cannot tell the difference.
            throw new UsernameNotFoundException("Technical accounts cannot use the login page");
        }
        return user;
    }
}
