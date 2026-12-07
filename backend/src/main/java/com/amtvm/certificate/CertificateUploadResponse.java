package com.amtvm.certificate;

import java.time.LocalDateTime;

/**
 * Result of uploading a certificate.
 *
 * @param duplicate true when the same SHA-256 fingerprint was already uploaded
 */
public record CertificateUploadResponse(Long id,
                                        String originalFilename,
                                        String contentType,
                                        long fileSize,
                                        String sha256Hash,
                                        boolean duplicate,
                                        LocalDateTime uploadedAt,
                                        ExtractionView extraction) {
}
