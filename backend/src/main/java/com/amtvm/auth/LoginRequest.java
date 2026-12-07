package com.amtvm.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * Credentials submitted by the login form.
 */
public record LoginRequest(
        @NotBlank(message = "Username is required") String username,
        @NotBlank(message = "Password is required") String password) {
}
