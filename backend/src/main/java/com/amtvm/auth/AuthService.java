package com.amtvm.auth;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amtvm.user.AccountStatus;
import com.amtvm.user.Role;
import com.amtvm.user.RoleRepository;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

/**
 * Account lifecycle: login, signup, password reset and password change.
 *
 * <p>Public signup can only create a Verifier. The account stays PENDING until an
 * administrator approves it. Reset tokens are single-use and stored only as
 * hashes. Password changes invalidate every previously issued JWT.</p>
 */
@Service
public class AuthService {

    private static final String RESET_MESSAGE =
            "If an account exists for that email, a reset link has been sent.";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final EmailService emailService;
    private final com.amtvm.security.JwtService jwtService;
    private final String resetBaseUrl;
    private final boolean exposeResetLink;
    private final long resetExpiryMinutes;

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       PasswordResetTokenRepository resetTokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       EmailService emailService,
                       com.amtvm.security.JwtService jwtService,
                       @Value("${app.auth.reset.base-url:http://localhost:5173/reset-password}") String resetBaseUrl,
                       @Value("${app.auth.reset.expose-link:false}") boolean exposeResetLink,
                       @Value("${app.auth.reset.expiry-minutes:30}") long resetExpiryMinutes) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.emailService = emailService;
        this.jwtService = jwtService;
        this.resetBaseUrl = resetBaseUrl;
        this.exposeResetLink = exposeResetLink;
        this.resetExpiryMinutes = resetExpiryMinutes;
    }

    /**
     * Sign in with either a username or an email address.
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String identifier = request.identifier() == null ? "" : request.identifier().trim();
        User user = identifier.contains("@")
                ? userRepository.findByEmailIgnoreCase(identifier).orElse(null)
                : userRepository.findByUsername(identifier).orElse(null);

        if (user == null) {
            // Same message as a wrong password: do not reveal which accounts exist.
            throw new BadCredentialsException("Invalid username/email or password.");
        }

        requireSignInAllowed(user);

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getUsername(), request.password()));

        List<String> roles = user.getRoles().stream().map(Role::getName).sorted().toList();
        String token = jwtService.generateToken(user.getUsername(), roles, user.getTokenVersion());

        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds(), UserSummary.from(user));
    }

    @Transactional(readOnly = true)
    public UserSummary me(String username) {
        return UserSummary.from(requireUser(username));
    }

    /**
     * Public signup. The account is created as PENDING and cannot sign in until
     * an administrator approves it.
     */
    @Transactional
    public AuthMessage signup(SignupRequest request) {
        PasswordPolicy.validate(request.password());
        PasswordPolicy.requireMatch(request.password(), request.confirmPassword());

        String username = request.username().trim().toLowerCase(Locale.ROOT);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String fullName = request.fullName().trim();

        if (userRepository.existsByUsername(username)) {
            throw new AuthException(HttpStatus.CONFLICT, "That username is already taken.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new AuthException(HttpStatus.CONFLICT, "An account with that email already exists.");
        }

        Role verifier = roleRepository.findByName("ROLE_VERIFIER")
                .orElseThrow(() -> new IllegalStateException("ROLE_VERIFIER is missing from the database."));

        User user = new User(username, email, fullName, passwordEncoder.encode(request.password()));
        user.setAccountStatus(AccountStatus.PENDING);
        user.setEnabled(false);
        user.addRole(verifier);
        userRepository.save(user);

        return new AuthMessage("Account created. An administrator must approve it before you can sign in.");
    }

    /**
     * Starts a reset. The response is always the same for known and unknown
     * emails so it cannot be used to discover registered accounts.
     */
    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);

        // Only usable, approved accounts receive a link. The caller is not told why.
        if (user == null || user.getAccountStatus() != AccountStatus.ACTIVE || !user.isEnabled()) {
            return new ForgotPasswordResponse(RESET_MESSAGE, null);
        }

        LocalDateTime now = LocalDateTime.now();
        List<PasswordResetToken> previous = resetTokenRepository.findByUserIdAndUsedAtIsNull(user.getId());
        previous.forEach(token -> token.markUsed(now));
        resetTokenRepository.saveAll(previous);

        String rawToken = ResetTokens.newRawToken();
        PasswordResetToken token = new PasswordResetToken(
                user, ResetTokens.hash(rawToken), now.plusMinutes(resetExpiryMinutes));
        resetTokenRepository.save(token);

        String resetUrl = buildResetUrl(rawToken);
        emailService.sendPasswordReset(user.getEmail(), user.getFullName(), resetUrl);

        return new ForgotPasswordResponse(RESET_MESSAGE, exposeResetLink ? resetUrl : null);
    }

    @Transactional
    public AuthMessage resetPassword(ResetPasswordRequest request) {
        PasswordPolicy.validate(request.newPassword());
        PasswordPolicy.requireMatch(request.newPassword(), request.confirmPassword());

        String hash = ResetTokens.hash(request.token().trim());
        PasswordResetToken token = resetTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> invalidResetToken());

        LocalDateTime now = LocalDateTime.now();
        if (!token.isUsable(now)) {
            throw invalidResetToken();
        }

        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.invalidateSessions();
        token.markUsed(now);

        userRepository.save(user);
        resetTokenRepository.save(token);

        return new AuthMessage("Password changed. You can now sign in with the new password.");
    }

    @Transactional
    public AuthMessage changePassword(String username, ChangePasswordRequest request) {
        User user = requireUser(username);

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }

        PasswordPolicy.validate(request.newPassword());
        PasswordPolicy.requireMatch(request.newPassword(), request.confirmPassword());

        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new AuthException(HttpStatus.BAD_REQUEST,
                    "Choose a password that is different from your current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.invalidateSessions();
        userRepository.save(user);

        return new AuthMessage("Password changed. Please sign in again.");
    }

    private void requireSignInAllowed(User user) {
        if (user.getAccountStatus() == AccountStatus.PENDING) {
            throw new AuthException(HttpStatus.FORBIDDEN,
                    "Your account is waiting for administrator approval.");
        }
        if (user.getAccountStatus() == AccountStatus.REJECTED) {
            throw new AuthException(HttpStatus.FORBIDDEN,
                    "Your account request was rejected. Please contact the administrator.");
        }
        if (!user.isEnabled()) {
            throw new AuthException(HttpStatus.FORBIDDEN,
                    "Your account is disabled. Please contact the administrator.");
        }
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("No user with username: " + username));
    }

    private String buildResetUrl(String rawToken) {
        String separator = resetBaseUrl.contains("?") ? "&" : "?";
        return resetBaseUrl + separator + "token=" + rawToken;
    }

    private AuthException invalidResetToken() {
        return new AuthException(HttpStatus.BAD_REQUEST,
                "This reset link is invalid or has expired. Please request a new one.");
    }
}
