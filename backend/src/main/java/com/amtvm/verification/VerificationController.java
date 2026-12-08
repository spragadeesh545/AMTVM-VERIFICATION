package com.amtvm.verification;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
 * {@code GET /api/verifications} lists history for the signed-in user. Phase 9 adds a
 * manual review note, a small summary of decisions and a CSV export of the same rows.</p>
 */
@RestController
@RequestMapping("/api/verifications")
public class VerificationController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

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

    @GetMapping("/summary")
    public DecisionSummary summary(@AuthenticationPrincipal UserDetails principal) {
        return verificationService.summary(principal.getUsername());
    }

    /**
     * Downloads the history as CSV. The UTF-8 marker at the front lets Excel open the
     * file with the correct encoding.
     */
    @GetMapping("/export.csv")
    public ResponseEntity<String> export(@AuthenticationPrincipal UserDetails principal) {
        String csv = "\uFEFF" + verificationService.exportCsv(principal.getUsername());
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"amtvm-history.csv\"")
                .body(csv);
    }

    @GetMapping("/{id}")
    public VerificationResponse get(@PathVariable Long id,
                                    @AuthenticationPrincipal UserDetails principal) {
        return verificationService.get(id, principal.getUsername());
    }

    @PostMapping("/{id}/review")
    public VerificationResponse review(@PathVariable Long id,
                                       @Valid @RequestBody ReviewRequest body,
                                       @AuthenticationPrincipal UserDetails principal) {
        return verificationService.review(id, principal.getUsername(), body.note());
    }
}
