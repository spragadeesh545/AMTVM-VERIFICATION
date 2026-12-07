package com.amtvm.evidence;

import com.amtvm.extraction.ExtractedFields;

/**
 * Everything an evidence module may look at.
 *
 * <p>Built once per verification by {@code EvidenceService}, then passed unchanged
 * to every module. Modules never query the database themselves.</p>
 */
public record EvidenceContext(ExtractedFields fields,
                              String textSource,
                              String text,
                              QrPayload qrPayload,
                              String sha256Hash,
                              String storedPath,
                              TrustedRecord trustedRecord,
                              String institutionCode,
                              String institutionName,
                              String verificationChannel,
                              boolean duplicate,
                              int priorUploadsWithSameHash) {
}
