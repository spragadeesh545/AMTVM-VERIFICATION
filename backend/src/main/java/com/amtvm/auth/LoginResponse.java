package com.amtvm.auth;

/**
 * Response returned by a successful login.
 *
 * @param token     the signed JWT
 * @param tokenType always "Bearer"
 * @param expiresIn token lifetime in seconds
 * @param user      the authenticated user's public details
 */
public record LoginResponse(String token, String tokenType, long expiresIn, UserSummary user) {
}
