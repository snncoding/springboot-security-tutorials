package com.snncoding.security.formlogin.web.form;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 02.10 Password Reset: the new password, twice, and the token of the link (a hidden field). */
public record NewPasswordForm(
        @NotBlank String token,

        @NotBlank(message = "Choose a password.")
        @Size(min = 12, max = 128, message = "The password needs 12 to 128 characters.")
        String password,

        String confirmPassword) {

    public static NewPasswordForm forToken(String token) {
        return new NewPasswordForm(token, "", "");
    }

    @AssertTrue(message = "The two passwords are not the same.")
    public boolean isPasswordConfirmed() {
        return password != null && password.equals(confirmPassword);
    }
}
