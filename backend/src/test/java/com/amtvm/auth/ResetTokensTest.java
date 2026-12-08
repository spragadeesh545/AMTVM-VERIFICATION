package com.amtvm.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ResetTokensTest {

    @Test
    @DisplayName("tokens are URL-safe, unique and long enough")
    void tokensAreSafeAndUnique() {
        String first = ResetTokens.newRawToken();
        String second = ResetTokens.newRawToken();

        assertNotEquals(first, second);
        assertTrue(first.length() >= 32);
        assertTrue(first.matches("[A-Za-z0-9_-]+"));
    }

    @Test
    @DisplayName("the stored hash is a deterministic 64-character SHA-256 value")
    void hashIsDeterministic() {
        String token = "sample-token";
        String hash = ResetTokens.hash(token);

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
        assertEquals(hash, ResetTokens.hash(token));
        assertNotEquals(hash, ResetTokens.hash("sample-token-2"));
    }
}
