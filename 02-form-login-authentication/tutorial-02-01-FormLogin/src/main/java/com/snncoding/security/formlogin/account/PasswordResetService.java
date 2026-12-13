package com.snncoding.security.formlogin.account;

import com.snncoding.security.formlogin.config.BookshopProperties;
import com.snncoding.security.formlogin.mail.Mailer;
import com.snncoding.security.formlogin.user.UserAccount;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 02.10 Password Reset: "forgot your password?" by mail.
 * <ol>
 *   <li>{@link #requestReset}: the user enters an email address. If an account has it, a link with a one-time
 *       token is mailed. The page says the same in both cases.</li>
 *   <li>{@link #isValid}: the link opens a form, only if the token is still usable.</li>
 *   <li>{@link #resetPassword}: the new password is stored, the token is spent, and every remembered browser
 *       of the user is forgotten: whoever stole the old password must not stay logged in.</li>
 * </ol>
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger("com.snncoding.security.formlogin.events.Account");

    private final UserAccountRepository users;
    private final AccountTokenService tokens;
    private final PasswordEncoder passwordEncoder;
    private final PersistentTokenRepository rememberMeTokens;
    private final Mailer mailer;
    private final BookshopProperties properties;

    public PasswordResetService(UserAccountRepository users, AccountTokenService tokens,
                                PasswordEncoder passwordEncoder, PersistentTokenRepository rememberMeTokens,
                                Mailer mailer, BookshopProperties properties) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.rememberMeTokens = rememberMeTokens;
        this.mailer = mailer;
        this.properties = properties;
    }

    @Transactional
    public void requestReset(String email) {
        Optional<UserAccount> account = users.findByEmailIgnoreCase(email.strip());
        if (account.isEmpty()) {
            // Nothing to send, and nothing to show: the page is the same.
            log.info("PASSWORD RESET requested for an unknown address");
            return;
        }
        UserAccount user = account.get();
        String token = tokens.issue(user, TokenPurpose.RESET_PASSWORD, properties.passwordResetTokenValidity());
        mailer.send(user.getEmail(), "Reset your bookshop password",
                "Hello " + user.getUsername() + ",\n"
                        + "somebody asked to reset the password of your bookshop account. Open this link to choose "
                        + "a new one:\n" + properties.baseUrl() + "/password/reset?token=" + token + "\n"
                        + "The link works once and expires in " + properties.passwordResetTokenValidity().toMinutes()
                        + " minutes. If you did not ask for it, ignore this mail: your password stays the same.");
        log.info("PASSWORD RESET mail sent: user={}", user.getUsername());
    }

    public boolean isValid(String token) {
        return tokens.peek(token, TokenPurpose.RESET_PASSWORD).isPresent();
    }

    /** True if the token was usable and the password was changed. */
    @Transactional
    public boolean resetPassword(String token, String newPassword) {
        Optional<UserAccount> account = tokens.consume(token, TokenPurpose.RESET_PASSWORD);
        if (account.isEmpty()) {
            return false;
        }
        UserAccount user = account.get();
        user.changePassword(passwordEncoder.encode(newPassword));
        // The mail reached the user: the address is proven, as with the verification link (02.11).
        user.markEmailVerified();
        // Forget every remembered browser: the old password may have been stolen (02.06).
        rememberMeTokens.removeUserTokens(user.getUsername());
        log.info("PASSWORD RESET done: user={}", user.getUsername());
        return true;
    }
}
