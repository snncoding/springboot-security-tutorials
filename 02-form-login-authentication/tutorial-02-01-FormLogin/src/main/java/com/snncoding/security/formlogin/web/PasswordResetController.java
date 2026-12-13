package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.account.PasswordResetService;
import com.snncoding.security.formlogin.web.form.EmailForm;
import com.snncoding.security.formlogin.web.form.NewPasswordForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 02.10 Password Reset: the pages. The rules are in {@link PasswordResetService}.
 */
@Controller
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    public PasswordResetController(PasswordResetService passwordResetService) {
        this.passwordResetService = passwordResetService;
    }

    @GetMapping("/password/forgot")
    public String forgotForm(Model model) {
        model.addAttribute("form", EmailForm.empty());
        return "forgot-password";
    }

    @PostMapping("/password/forgot")
    public String forgot(@Valid @ModelAttribute("form") EmailForm form, BindingResult errors) {
        if (errors.hasErrors()) {
            return "forgot-password";
        }
        passwordResetService.requestReset(form.email());
        // The same answer for every address: the page never says whether an account exists.
        return "redirect:/password/forgot?sent";
    }

    /** The link of the mail. Shows the form only for a usable token. */
    @GetMapping("/password/reset")
    public String resetForm(@RequestParam(required = false) String token, Model model) {
        if (!passwordResetService.isValid(token)) {
            return "link-invalid";
        }
        model.addAttribute("form", NewPasswordForm.forToken(token));
        return "reset-password";
    }

    @PostMapping("/password/reset")
    public String reset(@Valid @ModelAttribute("form") NewPasswordForm form, BindingResult errors) {
        if (errors.hasErrors()) {
            return passwordResetService.isValid(form.token()) ? "reset-password" : "link-invalid";
        }
        if (!passwordResetService.resetPassword(form.token(), form.password())) {
            return "link-invalid";
        }
        return "redirect:/login?reset";
    }
}
