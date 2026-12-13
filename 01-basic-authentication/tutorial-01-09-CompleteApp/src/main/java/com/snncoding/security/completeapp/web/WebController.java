package com.snncoding.security.completeapp.web;

import com.snncoding.security.completeapp.config.SecurityConfig;
import com.snncoding.security.completeapp.security.CurrentUser;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The web pages for people. Served by the web chain: form login, session.
 * <p>
 * Plain text keeps the example small; a real shop would render HTML templates here.
 * <p>
 * New in 01.09: the account page reads the user with {@link CurrentUser}; an admin page and an access-denied
 * page show the web chain's 403; a POST form action shows why tests need {@code csrf()}.
 */
@RestController
@Hidden
public class WebController {

    /** The home page: public. */
    @GetMapping(value = "/", produces = MediaType.TEXT_PLAIN_VALUE)
    public String home() {
        return "Welcome to the bookshop. Log in at /login to see your account.";
    }

    /** The account page: only after a form login; the login is kept in the session. */
    @GetMapping(value = "/account", produces = MediaType.TEXT_PLAIN_VALUE)
    public String account(@CurrentUser UserDetails user) {
        String authorities = String.join(", ", user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).sorted().toList());
        return "Your account, " + user.getUsername() + ". Authorities: " + authorities + ".";
    }

    /** New in 01.09: a form action. Like every POST of the web chain it needs a CSRF token. */
    @PostMapping(value = "/account/newsletter", produces = MediaType.TEXT_PLAIN_VALUE)
    public String subscribe(Principal principal) {
        return principal.getName() + " is now subscribed to the newsletter.";
    }

    /** New in 01.09: the administration page of the web chain. Rule: hasRole('ADMIN'). */
    @GetMapping(value = "/admin", produces = MediaType.TEXT_PLAIN_VALUE)
    public String admin(Principal principal) {
        return "Administration, signed in as " + principal.getName() + ".";
    }

    /**
     * New in 01.09: the page the web chain's AccessDeniedHandler forwards to. Every HTTP method, because a
     * refused POST is forwarded as a POST. The status stays 403.
     */
    @RequestMapping(value = SecurityConfig.ACCESS_DENIED_PAGE, produces = MediaType.TEXT_PLAIN_VALUE)
    public String accessDenied(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "Access denied. You are signed in, but this page is not for your account.";
    }
}
