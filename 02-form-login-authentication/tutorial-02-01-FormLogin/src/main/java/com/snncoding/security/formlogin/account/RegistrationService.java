package com.snncoding.security.formlogin.account;

import com.snncoding.security.formlogin.config.BookshopProperties;
import com.snncoding.security.formlogin.mail.Mailer;
import com.snncoding.security.formlogin.security.Roles;
import com.snncoding.security.formlogin.user.UserAccount;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import com.snncoding.security.formlogin.web.form.RegistrationForm;
import java.time.Clock;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 02.09 Registration and 02.11 Account Verification.
 * <p>
 * A new account is stored at once, but it cannot log in until the link of the verification mail is opened:
 * {@code email_verified} is false, and {@code JpaUserDetailsService} turns that into a disabled account.
 */
@Service
public class RegistrationService {

    /** What the controller needs to know about a registration. */
    public enum Outcome {
        /** A new account; a verification mail was sent. */
        REGISTERED,
        /** The user name is taken. The form says so: user names are public on the website anyway. */
        USERNAME_TAKEN,
        /**
         * The email address belongs to an existing account. The page says the same as for REGISTERED, and
         * the owner of the address gets a notice instead: the form does not reveal who is a customer.
         */
        EMAIL_ALREADY_REGISTERED
    }

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AccountTokenService tokens;
    private final Mailer mailer;
    private final BookshopProperties properties;
    private final Clock clock;

    public RegistrationService(UserAccountRepository users, PasswordEncoder passwordEncoder,
                               AccountTokenService tokens, Mailer mailer, BookshopProperties properties,
                               Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.mailer = mailer;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public Outcome register(RegistrationForm form) {
        String email = form.email().strip().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(form.username())) {
            return Outcome.USERNAME_TAKEN;
        }
        if (users.existsByEmailIgnoreCase(email)) {
            mailer.send(email, "Someone tried to register with your address",
                    "Somebody tried to create a bookshop account with this address, which already has one.\n"
                            + "If it was you: log in, or reset your password at " + properties.baseUrl()
                            + "/password/forgot\nIf it was not you, you can ignore this mail.");
            return Outcome.EMAIL_ALREADY_REGISTERED;
        }
        UserAccount account = users.save(new UserAccount(
                form.username(),
                email,
                // Never store the password: only its hash, {bcrypt}$2a$10$...
                passwordEncoder.encode(form.password()),
                Set.of(Roles.ROLE_USER),
                clock.instant()));
        sendVerificationMail(account);
        return Outcome.REGISTERED;
    }

    /** 02.11: the link of the verification mail. True if the token was valid; the account can log in now. */
    @Transactional
    public boolean verify(String token) {
        return tokens.consume(token, TokenPurpose.VERIFY_EMAIL)
                .map(account -> {
                    account.markEmailVerified();
                    return true;
                })
                .orElse(false);
    }

    /**
     * 02.11: "send the verification mail again". Only for an unverified account; for every other address
     * nothing happens, and the page says the same.
     */
    @Transactional
    public void resendVerification(String email) {
        users.findByEmailIgnoreCase(email.strip())
                .filter(account -> !account.isEmailVerified())
                .ifPresent(this::sendVerificationMail);
    }

    private void sendVerificationMail(UserAccount account) {
        String token = tokens.issue(account, TokenPurpose.VERIFY_EMAIL, properties.verificationTokenValidity());
        mailer.send(account.getEmail(), "Verify your email address",
                "Welcome to the bookshop, " + account.getUsername() + ".\n"
                        + "Open this link to activate your account:\n"
                        + properties.baseUrl() + "/verify?token=" + token + "\n"
                        + "The link works once and expires in " + properties.verificationTokenValidity().toHours()
                        + " hours.");
    }
}
