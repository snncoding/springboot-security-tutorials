package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.user.UserAccountRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The administration page: every user of the database (02.07). Rule: hasRole('ADMIN').
 * Administrators land here after login (02.03).
 */
@Controller
public class AdminController {

    private final UserAccountRepository users;

    public AdminController(UserAccountRepository users) {
        this.users = users;
    }

    @GetMapping("/admin")
    public String admin(Model model) {
        model.addAttribute("users", users.findAllByOrderByUsernameAsc());
        return "admin";
    }
}
