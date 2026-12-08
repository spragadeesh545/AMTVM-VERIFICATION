package com.amtvm.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.amtvm.security.JwtService;
import com.amtvm.user.AccountStatus;
import com.amtvm.user.Role;
import com.amtvm.user.RoleRepository;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordResetTokenRepository resetTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private EmailService emailService;
    @Mock private JwtService jwtService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, roleRepository, resetTokenRepository,
                passwordEncoder, authenticationManager, emailService, jwtService,
                "http://localhost:5173/reset-password", true, 30);
    }

    @Test
    @DisplayName("signup creates a pending verifier account")
    void signupCreatesPendingVerifier() {
        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(roleRepository.findByName("ROLE_VERIFIER")).thenReturn(Optional.of(new Role("ROLE_VERIFIER")));
        when(passwordEncoder.encode("Secret123")).thenReturn("encoded");

        AuthMessage message = service.signup(
                new SignupRequest("New User", "New@Example.com", "NewUser", "Secret123", "Secret123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();

        assertTrue(message.message().contains("administrator"));
        assertEquals("newuser", saved.getUsername());
        assertEquals("new@example.com", saved.getEmail());
        assertEquals(AccountStatus.PENDING, saved.getAccountStatus());
        assertFalse(saved.isEnabled());
        assertEquals(1, saved.getRoles().size());
    }

    @Test
    @DisplayName("signup rejects a duplicate username")
    void signupRejectsDuplicateUsername() {
        when(userRepository.existsByUsername("taken")).thenReturn(true);

        AuthException ex = assertThrows(AuthException.class,
                () -> service.signup(new SignupRequest("Name", "a@b.com", "taken", "Secret123", "Secret123")));
        assertEquals("That username is already taken.", ex.getMessage());
    }

    @Test
    @DisplayName("signup rejects mismatched passwords")
    void signupRejectsMismatch() {
        AuthException ex = assertThrows(AuthException.class,
                () -> service.signup(new SignupRequest("Name", "a@b.com", "user", "Secret123", "Secret124")));
        assertEquals("The two passwords do not match.", ex.getMessage());
    }

    @Test
    @DisplayName("a pending account cannot sign in")
    void pendingAccountCannotSignIn() {
        User pending = user(1L, "pending", "p@example.com", AccountStatus.PENDING, false);
        when(userRepository.findByUsername("pending")).thenReturn(Optional.of(pending));

        AuthException ex = assertThrows(AuthException.class,
                () -> service.login(new LoginRequest("pending", "Secret123")));
        assertTrue(ex.getMessage().contains("waiting for administrator approval"));
    }

    @Test
    @DisplayName("login works with an email address and uses the username internally")
    void loginByEmail() {
        User user = user(2L, "alice", "alice@example.com", AccountStatus.ACTIVE, true);
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("alice", List.of("ROLE_VERIFIER"), 0)).thenReturn("jwt");
        when(jwtService.getExpirationSeconds()).thenReturn(480L);

        LoginResponse response = service.login(new LoginRequest("alice@example.com", "Secret123"));

        assertEquals("jwt", response.token());
        assertEquals("alice", response.user().username());
        verify(authenticationManager).authenticate(argThat(authentication ->
                authentication.getPrincipal().equals("alice")));
    }

    @Test
    @DisplayName("forgot password gives the same response for an unknown email")
    void forgotUnknownEmailIsNeutral() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        ForgotPasswordResponse response = service.forgotPassword(
                new ForgotPasswordRequest("missing@example.com"));

        assertEquals("If an account exists for that email, a reset link has been sent.",
                response.message());
        assertNull(response.demoResetLink());
        verifyNoInteractions(emailService);
    }

    @Test
    @DisplayName("forgot password creates a token and sends the link for an active account")
    void forgotActiveAccountSendsLink() {
        User user = user(3L, "alice", "alice@example.com", AccountStatus.ACTIVE, true);
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(user));
        when(resetTokenRepository.findByUserIdAndUsedAtIsNull(3L)).thenReturn(List.of());

        ForgotPasswordResponse response = service.forgotPassword(
                new ForgotPasswordRequest("alice@example.com"));

        assertNotNull(response.demoResetLink());
        assertTrue(response.demoResetLink().startsWith("http://localhost:5173/reset-password?token="));
        verify(resetTokenRepository).save(any(PasswordResetToken.class));
        verify(emailService).sendPasswordReset(eq("alice@example.com"), eq("Test User"),
                contains("token="));
    }

    @Test
    @DisplayName("a valid reset token changes the password once and invalidates old sessions")
    void validResetChangesPassword() {
        User user = user(4L, "alice", "alice@example.com", AccountStatus.ACTIVE, true);
        String raw = "valid-token";
        PasswordResetToken token = new PasswordResetToken(
                user, ResetTokens.hash(raw), LocalDateTime.now().plusMinutes(30));
        when(resetTokenRepository.findByTokenHash(ResetTokens.hash(raw))).thenReturn(Optional.of(token));
        when(passwordEncoder.encode("NewSecret1")).thenReturn("new-hash");

        AuthMessage message = service.resetPassword(
                new ResetPasswordRequest(raw, "NewSecret1", "NewSecret1"));

        assertTrue(message.message().contains("sign in"));
        assertEquals("new-hash", user.getPasswordHash());
        assertEquals(1, user.getTokenVersion());
        assertNotNull(token.getUsedAt());
        verify(userRepository).save(user);
        verify(resetTokenRepository).save(token);
    }

    @Test
    @DisplayName("an expired reset token is rejected")
    void expiredResetRejected() {
        User user = user(5L, "alice", "alice@example.com", AccountStatus.ACTIVE, true);
        String raw = "expired-token";
        PasswordResetToken token = new PasswordResetToken(
                user, ResetTokens.hash(raw), LocalDateTime.now().minusMinutes(1));
        when(resetTokenRepository.findByTokenHash(ResetTokens.hash(raw))).thenReturn(Optional.of(token));

        AuthException ex = assertThrows(AuthException.class,
                () -> service.resetPassword(new ResetPasswordRequest(raw, "NewSecret1", "NewSecret1")));
        assertTrue(ex.getMessage().contains("invalid or has expired"));
    }

    @Test
    @DisplayName("change password rejects a wrong current password")
    void changePasswordRejectsWrongCurrent() {
        User user = user(6L, "alice", "alice@example.com", AccountStatus.ACTIVE, true);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        AuthException ex = assertThrows(AuthException.class,
                () -> service.changePassword("alice",
                        new ChangePasswordRequest("wrong", "NewSecret1", "NewSecret1")));
        assertEquals("Current password is incorrect.", ex.getMessage());
    }

    @Test
    @DisplayName("change password updates the hash and invalidates sessions")
    void changePasswordSucceeds() {
        User user = user(7L, "alice", "alice@example.com", AccountStatus.ACTIVE, true);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current", "hash")).thenReturn(true);
        when(passwordEncoder.matches("NewSecret1", "hash")).thenReturn(false);
        when(passwordEncoder.encode("NewSecret1")).thenReturn("new-hash");

        service.changePassword("alice", new ChangePasswordRequest("current", "NewSecret1", "NewSecret1"));

        assertEquals("new-hash", user.getPasswordHash());
        assertEquals(1, user.getTokenVersion());
        verify(userRepository).save(user);
    }

    private static User user(Long id, String username, String email,
                             AccountStatus status, boolean enabled) {
        User user = new User(username, email, "Test User", "hash");
        user.setAccountStatus(status);
        user.setEnabled(enabled);
        user.addRole(new Role("ROLE_VERIFIER"));
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
