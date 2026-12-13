package com.snncoding.security.formlogin.security;

import com.snncoding.security.formlogin.user.UserAccount;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 02.08 Database Authentication: the bridge between our {@link UserAccount} table and Spring Security.
 * <p>
 * Spring Security asks one question at login: "give me the user called X". This class answers it from the
 * database and translates our entity into Spring's {@link UserDetails}:
 * <ul>
 *   <li>password: the stored hash, compared by the DaoAuthenticationProvider with the PasswordEncoder;</li>
 *   <li>authorities: the rows of {@code app_user_authority};</li>
 *   <li>enabled: false if an administrator switched the account off OR the email is not verified yet;</li>
 *   <li>accountNonLocked: false for a locked account.</li>
 * </ul>
 * It is the only {@link UserDetailsService} bean, so Spring Security builds its DaoAuthenticationProvider with
 * it, without any configuration. It also implements {@link UserDetailsPasswordService}: old hashes are
 * upgraded at login (01.04), now in the database.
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
                // the login page cannot tell an unknown user from a wrong password.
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
                // 02.11: a user who has not opened the verification link cannot log in yet.
                .disabled(!account.canLogIn())
                .accountLocked(account.isAccountLocked())
                .build();
    }
}
