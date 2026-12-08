package com.amtvm.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Credentials submitted by the login form. The identifier may be either the
 * username or the email address registered on the account.
 */
public record LoginRequest(
        @NotBlank(message = "Username or email is required.") String identifier,
        @NotBlank(message = "Password is required.") String password) {
}
