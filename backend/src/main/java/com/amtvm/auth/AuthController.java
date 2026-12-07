package com.amtvm.auth;

import java.util.List;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.amtvm.user.Role;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

import jakarta.validation.Valid;

/**
 * Authentication endpoints.
 *
 * <p>Login is the only public endpoint. All other endpoints receive an
 * Authorization header containing the returned bearer token.</p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final com.amtvm.security.JwtService jwtService;

    public AuthController(AuthenticationManager authenticationManager,
                          UserRepository userRepository,
                          com.amtvm.security.JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        // Throws BadCredentialsException if the credentials are wrong.
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));

        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));

        List<String> roles = user.getRoles().stream().map(Role::getName).sorted().toList();
        String token = jwtService.generateToken(user.getUsername(), roles);

        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds(), UserSummary.from(user));
    }

    @GetMapping("/me")
    public UserSummary me(@AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));
        return UserSummary.from(user);
    }
}
