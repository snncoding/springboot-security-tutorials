package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.account.PasswordChangeService;
import com.snncoding.security.formlogin.security.CurrentUser;
import com.snncoding.security.formlogin.user.UserAccountRepository;
import com.snncoding.security.formlogin.web.form.ChangePasswordForm;
import jakarta.validation.Valid;
import org.springframework.security.authentication.RememberMeAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * The account pages of a logged-in user.
 */
@Controller
public class AccountController {

    private final UserAccountRepository users;
    private final PasswordChangeService passwordChangeService;

    public AccountController(UserAccountRepository users, PasswordChangeService passwordChangeService) {
        this.users = users;
        this.passwordChangeService = passwordChangeService;
    }

    /**
     * The start page of a customer after login (02.03). Shows the stored account (02.07) and HOW the user is
     * logged in: with the password, or remembered by a cookie (02.06).
     */
    @GetMapping("/account")
    public String account(@CurrentUser UserDetails user, Authentication authentication, Model model) {
        model.addAttribute("account", users.findByUsername(user.getUsername()).orElseThrow());
        model.addAttribute("remembered", authentication instanceof RememberMeAuthenticationToken);
        model.addAttribute("authenticationType", authentication.getClass().getSimpleName());
        return "account";
    }

    /** 02.12: a form that changes something. Without the CSRF token it never reaches this method. */
    @PostMapping("/account/newsletter")
    public String subscribe() {
        return "redirect:/account?subscribed";
    }

    /** Rule: fullyAuthenticated(). A remembered browser is sent to the login page first (02.06). */
    @GetMapping("/account/password")
    public String changePasswordForm(Model model) {
        model.addAttribute("form", ChangePasswordForm.empty());
        return "change-password";
    }

    @PostMapping("/account/password")
    public String changePassword(@CurrentUser UserDetails user,
                                 @Valid @ModelAttribute("form") ChangePasswordForm form, BindingResult errors) {
        if (errors.hasErrors()) {
            return "change-password";
        }
        if (!passwordChangeService.changePassword(user.getUsername(), form.currentPassword(), form.newPassword())) {
            errors.rejectValue("currentPassword", "wrong", "The current password is not correct.");
            return "change-password";
        }
        return "redirect:/account?passwordChanged";
    }
}
