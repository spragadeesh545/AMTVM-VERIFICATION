package com.amtvm.verification;

import java.util.List;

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
 * <p>{@code POST /api/verifications} runs every evidence check and the trust engine.
 * {@code GET /api/verifications} lists history for the signed-in user.</p>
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

    @GetMapping
    public List<VerificationSummary> history(@AuthenticationPrincipal UserDetails principal) {
        return verificationService.list(principal.getUsername());
    }

    @GetMapping("/{id}")
    public VerificationResponse get(@PathVariable Long id,
                                    @AuthenticationPrincipal UserDetails principal) {
        return verificationService.get(id, principal.getUsername());
    }
}
