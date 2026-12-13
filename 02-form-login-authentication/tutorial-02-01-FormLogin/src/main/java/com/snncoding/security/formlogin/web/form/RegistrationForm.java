package com.snncoding.security.formlogin.web.form;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 02.09 Registration: the fields of the registration form, with their rules.
 * <p>
 * Bean Validation checks the shape of the input. The rules that need the database (is the user name free?)
 * are checked by the RegistrationService. Module 12 adds a real password policy and a check against
 * known-compromised passwords.
 */
public record RegistrationForm(
        @NotBlank(message = "Choose a user name.")
        @Size(min = 3, max = 50, message = "The user name needs 3 to 50 characters.")
        @Pattern(regexp = "[a-z0-9._-]*", message = "Use lower-case letters, digits, '.', '_' or '-'.")
        String username,

        @NotBlank(message = "Enter your email address.")
        @Email(message = "This is not an email address.")
        @Size(max = 254, message = "The email address is too long.")
        String email,

        @NotBlank(message = "Choose a password.")
        @Size(min = 12, max = 128, message = "The password needs 12 to 128 characters.")
        String password,

        String confirmPassword) {

    public static RegistrationForm empty() {
        return new RegistrationForm("", "", "", "");
    }

    @AssertTrue(message = "The two passwords are not the same.")
    public boolean isPasswordConfirmed() {
        return password != null && password.equals(confirmPassword);
    }

    @AssertTrue(message = "The password must not contain the user name.")
    public boolean isPasswordWithoutUsername() {
        return password == null || username == null || username.isBlank()
                || !password.toLowerCase().contains(username.toLowerCase());
    }
}
