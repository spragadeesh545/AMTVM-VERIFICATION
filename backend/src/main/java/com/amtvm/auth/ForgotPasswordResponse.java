package com.amtvm.auth;

/**
 * Response to a forgot-password request.
 *
 * @param demoResetLink only populated when the demo fallback is enabled and the
 *                      account exists; production responses leave it null so the
 *                      response cannot reveal whether an email is registered
 */
public record ForgotPasswordResponse(String message, String demoResetLink) {
}
