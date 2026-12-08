package com.amtvm.verification;

import java.time.LocalDateTime;

/**
 * One row of the verification history.
 */
public record VerificationSummary(Long requestId,
                                  Long certificateId,
                                  String originalFilename,
                                  String registerNumber,
                                  String institutionCode,
                                  String decision,
                                  Double trustScore,
                                  Double confidence,
                                  LocalDateTime createdAt,
                                  boolean reviewed,
                                  String reviewNote) {
}
