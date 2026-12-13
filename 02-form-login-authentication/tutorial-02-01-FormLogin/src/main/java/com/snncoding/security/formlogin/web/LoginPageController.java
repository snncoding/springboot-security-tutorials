package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.security.LoginFailureHandler;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 02.02 Custom Login Page: OUR page for GET /login.
 * <p>
 * Only the page. The POST of the form goes to {@code UsernamePasswordAuthenticationFilter}, which checks the
 * user name and password before any controller is reached. There is no {@code @PostMapping("/login")}.
 * <p>
 * The page reads the query parameters the security handlers add: {@code ?error} (02.04), {@code ?logout}
 * (02.05), and our own {@code ?verified} (02.11) and {@code ?reset} (02.10).
 */
@Controller
public class LoginPageController {

    @GetMapping("/login")
    public String loginPage(HttpSession session, Model model) {
        // 02.04: the user name of the last failed attempt, kept by the failure handler. Never the password.
        Object lastUsername = session.getAttribute(LoginFailureHandler.LAST_USERNAME);
        model.addAttribute("lastUsername", lastUsername == null ? "" : lastUsername);
        return "login";
    }

    /**
     * 02.05: GET /logout shows a confirmation page with a POST form. The LogoutFilter only reacts to
     * POST /logout, because a GET could be triggered by any other website (an image, a link).
     */
    @GetMapping("/logout")
    public String logoutPage() {
        return "logout";
    }
}
