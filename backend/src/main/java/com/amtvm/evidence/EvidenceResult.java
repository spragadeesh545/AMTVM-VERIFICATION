package com.amtvm.evidence;

import java.util.Map;

/**
 * One evidence source's finding.
 *
 * <p>This is the only shape the AMTVM engine understands. It never sees how the
 * evidence was produced, which keeps the engine independent of PDFBox, OCR, ZXing
 * and the database.</p>
 *
 * @param type        which source produced this
 * @param available   false when the source could not be used at all
 * @param status      the outcome of the check
 * @param trustValue  normalised support for the certificate, 0.0 .. 1.0
 * @param explanation one human-readable sentence
 * @param details     structured facts for the report
 */
public record EvidenceResult(EvidenceType type,
                             boolean available,
                             EvidenceStatus status,
                             double trustValue,
                             String explanation,
                             Map<String, Object> details) {

    public EvidenceResult {
        details = details == null ? Map.of() : Map.copyOf(details);
        trustValue = clamp(trustValue);
    }

    /** A source that could not be used. Never treated as fraud on its own. */
    public static EvidenceResult unavailable(EvidenceType type, String explanation) {
        return new EvidenceResult(type, false, EvidenceStatus.UNAVAILABLE, 0.0, explanation, Map.of());
    }

    public static EvidenceResult of(EvidenceType type, EvidenceStatus status,
                                    double trustValue, String explanation,
                                    Map<String, Object> details) {
        return new EvidenceResult(type, true, status, trustValue, explanation, details);
    }

    public static EvidenceResult error(EvidenceType type, String explanation) {
        return new EvidenceResult(type, false, EvidenceStatus.ERROR, 0.0, explanation, Map.of());
    }

    private static double clamp(double value) {
        if (Double.isNaN(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }
}
