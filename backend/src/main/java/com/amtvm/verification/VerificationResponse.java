package com.amtvm.verification;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Result of a verification run, including the trust engine's full reasoning.
 *
 * @param decision   enum name, e.g. {@code REQUIRES_MANUAL_REVIEW}
 * @param reason     plain-language justification shown to the verifier
 * @param coverage   share of the evidence that was usable, 0.0 .. 1.0
 * @param conflicts  contradictions found, strongest first
 */
public record VerificationResponse(Long requestId,
                                   Long certificateId,
                                   String originalFilename,
                                   String registerNumber,
                                   String institutionCode,
                                   String institutionName,
                                   String verificationChannel,
                                   String status,
                                   String decision,
                                   Double trustScore,
                                   Double confidence,
                                   Double coverage,
                                   String reason,
                                   String modelVersion,
                                   List<ConflictView> conflicts,
                                   LocalDateTime createdAt,
                                   List<EvidenceView> evidence,
                                   String reviewNote,
                                   String reviewedBy,
                                   LocalDateTime reviewedAt) {
}
