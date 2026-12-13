package com.snncoding.security.formlogin.account;

import com.snncoding.security.formlogin.user.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changing the password while logged in. The page is only open after a real login with the password, not
 * after a remember-me login (rule {@code fullyAuthenticated()}, 02.06).
 */
@Service
public class PasswordChangeService {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PersistentTokenRepository rememberMeTokens;

    public PasswordChangeService(UserAccountRepository users, PasswordEncoder passwordEncoder,
                                 PersistentTokenRepository rememberMeTokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.rememberMeTokens = rememberMeTokens;
    }

    /** False if the current password is wrong. */
    @Transactional
    public boolean changePassword(String username, String currentPassword, String newPassword) {
        return users.findByUsername(username)
                .filter(user -> passwordEncoder.matches(currentPassword, user.getPassword()))
                .map(user -> {
                    user.changePassword(passwordEncoder.encode(newPassword));
                    // Other remembered browsers must log in again with the new password.
                    rememberMeTokens.removeUserTokens(username);
                    return true;
                })
                .orElse(false);
    }
}
