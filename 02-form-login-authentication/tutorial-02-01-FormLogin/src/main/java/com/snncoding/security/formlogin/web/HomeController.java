package com.snncoding.security.formlogin.web;

import com.snncoding.security.formlogin.config.SecurityConfig;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** The public pages: the home page and the access-denied page. */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "index";
    }

    /**
     * The page the AccessDeniedHandler forwards to (since 01.09). Every HTTP method, because a refused POST
     * (for example one without a CSRF token, 02.12) is forwarded as a POST. The status stays 403.
     */
    @RequestMapping(SecurityConfig.ACCESS_DENIED_PAGE)
    public String accessDenied(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "access-denied";
    }
}
