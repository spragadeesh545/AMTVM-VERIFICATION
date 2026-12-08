package com.amtvm.auth;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    @DisplayName("a short password is rejected")
    void shortPasswordRejected() {
        AuthException ex = assertThrows(AuthException.class, () -> PasswordPolicy.validate("Ab1"));
        assertEquals("Password must be at least 8 characters long.", ex.getMessage());
    }

    @Test
    @DisplayName("a password without a digit is rejected")
    void missingDigitRejected() {
        AuthException ex = assertThrows(AuthException.class, () -> PasswordPolicy.validate("abcdefgh"));
        assertEquals("Password must contain at least one letter and one number.", ex.getMessage());
    }

    @Test
    @DisplayName("a password without a letter is rejected")
    void missingLetterRejected() {
        AuthException ex = assertThrows(AuthException.class, () -> PasswordPolicy.validate("12345678"));
        assertEquals("Password must contain at least one letter and one number.", ex.getMessage());
    }

    @Test
    @DisplayName("a valid password passes and mismatched confirmation is rejected")
    void validPasswordAndMatch() {
        assertDoesNotThrow(() -> PasswordPolicy.validate("Secret123"));
        assertDoesNotThrow(() -> PasswordPolicy.requireMatch("Secret123", "Secret123"));
        assertThrows(AuthException.class, () -> PasswordPolicy.requireMatch("Secret123", "Secret124"));
    }
}
