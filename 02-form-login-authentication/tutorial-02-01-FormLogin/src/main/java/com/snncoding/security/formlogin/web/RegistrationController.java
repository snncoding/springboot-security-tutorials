package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.account.RegistrationService;
import com.snncoding.security.formlogin.web.form.EmailForm;
import com.snncoding.security.formlogin.web.form.RegistrationForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 02.09 Registration and 02.11 Account Verification: the pages.
 */
@Controller
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping("/register")
    public String registrationForm(Model model) {
        model.addAttribute("form", RegistrationForm.empty());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult errors) {
        if (errors.hasErrors()) {
            return "register";
        }
        RegistrationService.Outcome outcome = registrationService.register(form);
        if (outcome == RegistrationService.Outcome.USERNAME_TAKEN) {
            errors.rejectValue("username", "taken", "This user name is taken. Choose another one.");
            return "register";
        }
        // REGISTERED and EMAIL_ALREADY_REGISTERED look the same: "check your mail" (Post/Redirect/Get).
        return "redirect:/register/check-email";
    }

    @GetMapping("/register/check-email")
    public String checkEmail() {
        return "check-email";
    }

    /** The link of the verification mail. A GET, because it is clicked in a mail program. */
    @GetMapping("/verify")
    public String verify(@RequestParam(required = false) String token) {
        return registrationService.verify(token) ? "redirect:/login?verified" : "link-invalid";
    }

    @GetMapping("/verify/resend")
    public String resendForm(Model model) {
        model.addAttribute("form", EmailForm.empty());
        return "resend-verification";
    }

    @PostMapping("/verify/resend")
    public String resend(@Valid @ModelAttribute("form") EmailForm form, BindingResult errors) {
        if (errors.hasErrors()) {
            return "resend-verification";
        }
        registrationService.resendVerification(form.email());
        return "redirect:/register/check-email";
    }
}
