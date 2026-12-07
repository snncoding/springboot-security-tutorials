package com.snncoding.security.authenticationprovider.web;

import io.swagger.v3.oas.annotations.Hidden;
import java.security.Principal;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The web pages for people. Served by the web chain: form login, session.
 * <p>
 * Plain text keeps the example small; a real shop would render HTML templates here.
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
    public String account(Principal principal) {
        return "Your account, " + principal.getName() + ".";
    }
}
