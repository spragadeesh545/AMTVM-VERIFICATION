package com.amtvm.auth;

import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;

/**
 * One password policy for signup, reset and change-password.
 *
 * <p>Eight characters, at least one letter and one number. The upper bound is
 * BCrypt's practical input limit.</p>
 */
public final class PasswordPolicy {

    private static final Pattern LETTER = Pattern.compile(".*[A-Za-z].*");
    private static final Pattern DIGIT = Pattern.compile(".*\\d.*");

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.length() < 8) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "Password must be at least 8 characters long.");
        }
        if (password.length() > 72) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "Password must be 72 characters or fewer.");
        }
        if (!LETTER.matcher(password).matches() || !DIGIT.matcher(password).matches()) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "Password must contain at least one letter and one number.");
        }
    }

    public static void requireMatch(String password, String confirmation) {
        if (password == null || !password.equals(confirmation)) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "The two passwords do not match.");
        }
    }
}
