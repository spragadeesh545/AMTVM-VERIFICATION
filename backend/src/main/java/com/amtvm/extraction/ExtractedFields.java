package com.amtvm.extraction;

/**
 * Academic fields recovered from a certificate.
 *
 * <p>Values are kept as strings on purpose: OCR output is noisy, so raw text is
 * preserved and normalised later by the evidence modules, where mismatches are
 * compared with explicit tolerances.</p>
 */
public record ExtractedFields(String studentName,
                              String registerNumber,
                              String course,
                              String department,
                              String cgpa,
                              String passingYear,
                              String certificateId) {

    public static ExtractedFields empty() {
        return new ExtractedFields(null, null, null, null, null, null, null);
    }
}
