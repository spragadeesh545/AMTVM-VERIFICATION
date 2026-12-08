package com.amtvm.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Public signup form. A signup can only create a Verifier account.
 */
public record SignupRequest(
        @NotBlank(message = "Full name is required.")
        @Size(min = 2, max = 120, message = "Full name must be 2 to 120 characters.")
        String fullName,

        @NotBlank(message = "Email is required.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 120, message = "Email must be 120 characters or fewer.")
        String email,

        @NotBlank(message = "Username is required.")
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,60}$",
                message = "Username must be 3 to 60 characters: letters, numbers, dot, dash or underscore.")
        String username,

        @NotBlank(message = "Password is required.")
        @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters.")
        String password,

        @NotBlank(message = "Please confirm your password.")
        String confirmPassword) {
}
