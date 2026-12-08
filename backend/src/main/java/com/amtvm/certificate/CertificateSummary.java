package com.amtvm.certificate;

import java.time.LocalDateTime;

/**
 * A row in the shared certificate library.
 *
 * @param verifiedByMe      true when the signed-in verifier already ran a check on it
 * @param verificationCount how many verifiers have checked this document
 * @param lastDecision      the most recent decision, or null when nobody has checked it
 * @param lastVerificationId the most recent request id, so the UI can open the result
 * @param shared            true when verifiers can currently see the document
 */
public record CertificateSummary(Long id,
                                 String originalFilename,
                                 String contentType,
                                 long fileSize,
                                 LocalDateTime uploadedAt,
                                 String uploadedByUsername,
                                 String uploadedByFullName,
                                 boolean verifiedByMe,
                                 long verificationCount,
                                 String lastDecision,
                                 Long lastVerificationId,
                                 boolean shared) {
}
