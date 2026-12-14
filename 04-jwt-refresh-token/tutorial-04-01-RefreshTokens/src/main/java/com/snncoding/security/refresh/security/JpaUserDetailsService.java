package com.snncoding.security.refresh.security;

import com.snncoding.security.refresh.user.UserAccount;
import com.snncoding.security.refresh.user.UserAccountRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Since 02.08: the bridge between our {@link UserAccount} table and Spring Security.
 * <p>
 * It is asked once per login and, since 04.04, once per refresh (are the account and the roles still the
 * same?). At login the {@code DaoAuthenticationProvider} behind
 * {@code POST /api/auth/login}. Requests with a token do NOT come here: the token already says who the caller
 * is and which roles they have (03.06). That is the price and the benefit of a stateless token (Chapter 11).
 */
@Service
public class JpaUserDetailsService implements UserDetailsService, UserDetailsPasswordService {

    private final UserAccountRepository users;

    public JpaUserDetailsService(UserAccountRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserAccount account = users.findByUsername(username)
                // The DaoAuthenticationProvider turns this into a BadCredentialsException:
                // the login API cannot tell an unknown user from a wrong password.
                .orElseThrow(() -> new UsernameNotFoundException("No user " + username));
        return toUserDetails(account);
    }

    @Override
    @Transactional
    public UserDetails updatePassword(UserDetails user, String newPassword) {
        UserAccount account = users.findByUsername(user.getUsername())
                .orElseThrow(() -> new UsernameNotFoundException("No user " + user.getUsername()));
        account.changePassword(newPassword);
        return toUserDetails(account);
    }

    static UserDetails toUserDetails(UserAccount account) {
        return User.withUsername(account.getUsername())
                .password(account.getPassword())
                .authorities(account.getAuthorities().toArray(String[]::new))
                .disabled(!account.canLogIn())
                .accountLocked(account.isAccountLocked())
                .build();
    }
}
