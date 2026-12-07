package com.amtvm.verification;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Verification endpoints.
 *
 * <p>{@code POST /api/verifications} runs every evidence check against an already
 * uploaded certificate. Scoring and the final decision arrive in Phase 5.</p>
 */
@RestController
@RequestMapping("/api/verifications")
public class VerificationController {

    private final VerificationService verificationService;

    public VerificationController(VerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @PostMapping
    public VerificationResponse verify(@Valid @RequestBody VerifyRequest body,
                                       @AuthenticationPrincipal UserDetails principal) {
        return verificationService.verify(body.certificateId(), principal.getUsername());
    }

    @GetMapping("/{id}")
    public VerificationResponse get(@PathVariable Long id,
                                    @AuthenticationPrincipal UserDetails principal) {
        return verificationService.get(id, principal.getUsername());
    }
}
