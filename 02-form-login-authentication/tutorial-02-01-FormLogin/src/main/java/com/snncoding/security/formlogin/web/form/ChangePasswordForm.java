package com.snncoding.security.formlogin.web.form;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Changing the password while logged in: the current one, and the new one twice. */
public record ChangePasswordForm(
        @NotBlank(message = "Enter your current password.")
        String currentPassword,

        @NotBlank(message = "Choose a password.")
        @Size(min = 12, max = 128, message = "The password needs 12 to 128 characters.")
        String newPassword,

        String confirmPassword) {

    public static ChangePasswordForm empty() {
        return new ChangePasswordForm("", "", "");
    }

    @AssertTrue(message = "The two passwords are not the same.")
    public boolean isPasswordConfirmed() {
        return newPassword != null && newPassword.equals(confirmPassword);
    }
}
