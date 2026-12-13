package com.snncoding.security.formlogin.web.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** "Forgot your password?" and "Send the verification mail again": one email address. */
public record EmailForm(
        @NotBlank(message = "Enter your email address.")
        @Email(message = "This is not an email address.")
        String email) {

    public static EmailForm empty() {
        return new EmailForm("");
    }
}
