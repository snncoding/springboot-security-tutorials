package com.snncoding.security.formlogin.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** The support area. Rule: hasAnyRole('SUPPORT', 'ADMIN'). */
@Controller
public class SupportController {

    @GetMapping("/support")
    public String support() {
        return "support";
    }
}
