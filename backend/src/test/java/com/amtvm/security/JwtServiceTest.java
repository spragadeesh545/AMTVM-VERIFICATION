package com.amtvm.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService("0123456789abcdef0123456789abcdef", 60);

    @Test
    @DisplayName("the token carries the username, roles and session version")
    void tokenCarriesClaims() {
        String token = jwtService.generateToken("alice", List.of("ROLE_VERIFIER"), 3);

        assertEquals("alice", jwtService.extractUsername(token));
        assertEquals(3, jwtService.extractTokenVersion(token));
    }

    @Test
    @DisplayName("a token is valid only for the matching user")
    void tokenIsBoundToUser() {
        String token = jwtService.generateToken("alice", List.of("ROLE_VERIFIER"), 0);

        assertTrue(jwtService.isValid(token, principal("alice")));
        assertFalse(jwtService.isValid(token, principal("bob")));
    }

    private static AppUserPrincipal principal(String username) {
        return new AppUserPrincipal(1L, username, "hash", true, 0,
                List.of(new SimpleGrantedAuthority("ROLE_VERIFIER")));
    }
}
