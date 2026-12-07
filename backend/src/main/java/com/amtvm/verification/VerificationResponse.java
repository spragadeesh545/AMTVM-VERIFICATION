package com.amtvm.verification;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Result of a verification run.
 *
 * <p>Phase 4 fills everything except {@code decision}, {@code trustScore} and
 * {@code confidence}, which arrive with the engine in Phase 5.</p>
 */
public record VerificationResponse(Long requestId,
                                   Long certificateId,
                                   String registerNumber,
                                   String institutionCode,
                                   String institutionName,
                                   String verificationChannel,
                                   String status,
                                   String decision,
                                   Double trustScore,
                                   Double confidence,
                                   LocalDateTime createdAt,
                                   List<EvidenceView> evidence) {
}
