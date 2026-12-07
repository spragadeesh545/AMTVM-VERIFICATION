package com.amtvm.trust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.amtvm.evidence.EvidenceContext;
import com.amtvm.evidence.EvidenceResult;
import com.amtvm.evidence.EvidenceStatus;
import com.amtvm.evidence.EvidenceType;
import com.amtvm.evidence.TrustedRecord;
import com.amtvm.extraction.ExtractedFields;

class TrustEngineTest {

    private final TrustEngine engine = new TrustEngine();

    // ------------------------------------------------------------------
    // The four decisions
    // ------------------------------------------------------------------

    @Test
    @DisplayName("a genuine certificate with every check passing is VERIFIED")
    void genuineIsVerified() {
        TrustVector vector = engine.evaluate(allPassing(), issuerContext(true, "API"));

        assertEquals(Decision.VERIFIED, vector.decision());
        assertEquals(1.0, vector.score(), 0.0001);
        assertEquals(1.0, vector.confidence(), 0.0001);
        assertTrue(vector.recordConfirmed());
        assertFalse(vector.hasConflicts());
    }

    @Test
    @DisplayName("a tampered CGPA is SUSPICIOUS even when six other checks pass")
    void tamperedCgpaIsSuspicious() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith("cgpa", 0.0, 0.75));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(Decision.SUSPICIOUS, vector.decision());
        assertEquals(0.45, vector.score(), 0.0001);
        assertEquals(1, vector.conflicts().size());
        assertEquals(Conflict.Severity.CRITICAL, vector.conflicts().get(0).severity());
        assertTrue(vector.reason().contains("cgpa"), vector.reason());
    }

    @Test
    @DisplayName("a misspelled name needs a person, not an automatic rejection")
    void tamperedNameNeedsManualReview() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith("studentName", 0.90, 0.88));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
        assertEquals(0.70, vector.score(), 0.0001);
        assertEquals(Conflict.Severity.MAJOR, vector.conflicts().get(0).severity());
    }

    @Test
    @DisplayName("no trustworthy issuer source is INCONCLUSIVE, never a guess")
    void noIssuerSourceIsInconclusive() {
        List<EvidenceResult> results = new ArrayList<>();
        results.add(EvidenceResult.unavailable(EvidenceType.ACADEMIC_RECORD, "no record"));
        results.add(passing(EvidenceType.OCR_TEXT));
        results.add(EvidenceResult.unavailable(EvidenceType.QR_CODE, "no qr"));
        results.add(EvidenceResult.unavailable(EvidenceType.SIGNATURE, "no qr"));
        results.add(passing(EvidenceType.HASH));
        results.add(passing(EvidenceType.DUPLICATE));
        results.add(EvidenceResult.of(EvidenceType.CONSISTENCY, EvidenceStatus.PARTIAL_MATCH,
                0.88, "one check failed", Map.of()));

        TrustVector vector = engine.evaluate(results, issuerContext(false, null));

        assertEquals(Decision.INCONCLUSIVE, vector.decision());
        assertTrue(vector.reason().contains("ISSUER VERIFICATION UNAVAILABLE"), vector.reason());
    }

    // ------------------------------------------------------------------
    // Rules that must hold
    // ------------------------------------------------------------------

    @Test
    @DisplayName("a broken signature is SUSPICIOUS even when everything else agrees")
    void invalidSignatureIsSuspicious() {
        List<EvidenceResult> results = allPassing();
        replace(results, EvidenceResult.of(EvidenceType.SIGNATURE, EvidenceStatus.INVALID,
                0.0, "signature does not match", Map.of()));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(Decision.SUSPICIOUS, vector.decision());
        assertEquals(0.20, vector.score(), 0.0001);
        assertEquals(Conflict.Severity.HARD_FAIL, vector.conflicts().get(0).severity());
    }

    @Test
    @DisplayName("a valid QR and signature alone can never produce VERIFIED")
    void qrAndSignatureAloneCannotVerify() {
        List<EvidenceResult> results = allPassing();
        replace(results, EvidenceResult.unavailable(EvidenceType.ACADEMIC_RECORD, "no record"));

        TrustVector vector = engine.evaluate(results, issuerContext(false, "API"));

        assertNotEquals(Decision.VERIFIED, vector.decision());
        assertEquals(Decision.INCONCLUSIVE, vector.decision());
        assertEquals(1.0, vector.score(), 0.0001);
        assertFalse(vector.recordConfirmed());
    }

    @Test
    @DisplayName("a repeated file is a warning and goes to manual review")
    void duplicateNeedsManualReview() {
        List<EvidenceResult> results = allPassing();
        replace(results, EvidenceResult.of(EvidenceType.DUPLICATE, EvidenceStatus.DUPLICATE_FOUND,
                0.20, "uploaded before", Map.of()));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
        assertEquals(0.84, vector.score(), 0.0001);
        assertFalse(vector.hasConflicts());
    }

    @Test
    @DisplayName("too little usable evidence is INCONCLUSIVE")
    void tooLittleEvidenceIsInconclusive() {
        List<EvidenceResult> results = new ArrayList<>();
        results.add(EvidenceResult.unavailable(EvidenceType.ACADEMIC_RECORD, "no record"));
        results.add(passing(EvidenceType.OCR_TEXT));
        results.add(EvidenceResult.unavailable(EvidenceType.QR_CODE, "no qr"));
        results.add(EvidenceResult.unavailable(EvidenceType.SIGNATURE, "no qr"));
        results.add(passing(EvidenceType.HASH));
        results.add(passing(EvidenceType.DUPLICATE));
        results.add(EvidenceResult.unavailable(EvidenceType.CONSISTENCY, "no fields"));

        TrustVector vector = engine.evaluate(results, issuerContext(false, "API"));

        assertEquals(Decision.INCONCLUSIVE, vector.decision());
        assertTrue(vector.coverage() < 0.40);
    }

    @Test
    @DisplayName("high score but low confidence cannot be VERIFIED")
    void lowConfidencePreventsVerified() {
        List<EvidenceResult> results = allPassing();
        replace(results, EvidenceResult.unavailable(EvidenceType.QR_CODE, "no qr"));
        replace(results, EvidenceResult.unavailable(EvidenceType.SIGNATURE, "no qr"));
        replace(results, EvidenceResult.unavailable(EvidenceType.HASH, "file missing"));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(1.0, vector.score(), 0.0001);
        assertTrue(vector.confidence() < 0.70, "confidence was " + vector.confidence());
        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
    }

    @Test
    @DisplayName("a missing QR still verifies, with visibly lower confidence")
    void missingQrVerifiesWithLowerConfidence() {
        List<EvidenceResult> results = allPassing();
        replace(results, EvidenceResult.unavailable(EvidenceType.QR_CODE, "no qr"));
        replace(results, EvidenceResult.unavailable(EvidenceType.SIGNATURE, "no qr"));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(Decision.VERIFIED, vector.decision());
        assertEquals(0.73, vector.confidence(), 0.0001);
        assertTrue(vector.confidence() < 1.0);
    }

    @Test
    @DisplayName("a name that is a different person is a critical conflict")
    void completelyDifferentNameIsCritical() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith("studentName", 0.10, 0.70));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(Decision.SUSPICIOUS, vector.decision());
        assertEquals(Conflict.Severity.CRITICAL, vector.conflicts().get(0).severity());
    }

    // ------------------------------------------------------------------
    // Adaptive weighting
    // ------------------------------------------------------------------

    @Test
    @DisplayName("poor OCR lowers the vote of the text-derived record check")
    void poorOcrReducesRecordWeight() {
        List<EvidenceResult> goodOcr = allPassing();
        List<EvidenceResult> poorOcr = allPassing();
        replace(poorOcr, EvidenceResult.of(EvidenceType.OCR_TEXT, EvidenceStatus.PARTIAL_MATCH,
                0.50, "text read badly", Map.of()));

        double goodShare = engine.evaluate(goodOcr, issuerContext(true, "API"))
                .weightShare().get(EvidenceType.ACADEMIC_RECORD);
        double poorShare = engine.evaluate(poorOcr, issuerContext(true, "API"))
                .weightShare().get(EvidenceType.ACADEMIC_RECORD);

        assertTrue(poorShare < goodShare,
                "poor OCR share " + poorShare + " should be below good OCR share " + goodShare);
    }

    @Test
    @DisplayName("the available votes add up to one and the score stays in range")
    void weightsAndScoreAreWellFormed() {
        TrustVector vector = engine.evaluate(allPassing(), issuerContext(true, "API"));

        double total = vector.weightShare().values().stream().mapToDouble(Double::doubleValue).sum();
        assertEquals(1.0, total, 0.0001);
        assertTrue(vector.score() >= 0.0 && vector.score() <= 1.0);
        assertTrue(vector.confidence() >= 0.0 && vector.confidence() <= 1.0);
    }

    // ------------------------------------------------------------------
    // Fixtures
    // ------------------------------------------------------------------

    private List<EvidenceResult> allPassing() {
        List<EvidenceResult> results = new ArrayList<>();
        results.add(recordWith(null, 1.0, 1.0));
        results.add(passing(EvidenceType.OCR_TEXT));
        results.add(passing(EvidenceType.QR_CODE));
        results.add(passing(EvidenceType.SIGNATURE));
        results.add(passing(EvidenceType.HASH));
        results.add(passing(EvidenceType.DUPLICATE));
        results.add(passing(EvidenceType.CONSISTENCY));
        return results;
    }

    private EvidenceResult passing(EvidenceType type) {
        EvidenceStatus status = switch (type) {
            case ACADEMIC_RECORD, QR_CODE, DUPLICATE -> EvidenceStatus.MATCH;
            default -> EvidenceStatus.VALID;
        };
        return EvidenceResult.of(type, status, 1.0, "passes", Map.of());
    }

    /**
     * Builds an academic-record result. When {@code mismatchedField} is given, the
     * details carry that field's similarity so the engine can classify the conflict.
     */
    private EvidenceResult recordWith(String mismatchedField, double similarity, double trust) {
        Map<String, Object> details = new LinkedHashMap<>();
        if (mismatchedField != null) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("document", "document value");
            entry.put("record", "record value");
            entry.put("similarity", similarity);
            entry.put("weight", 0.25);
            details.put(mismatchedField, entry);
        }
        EvidenceStatus status = trust >= 0.95 ? EvidenceStatus.MATCH
                : trust >= 0.60 ? EvidenceStatus.PARTIAL_MATCH : EvidenceStatus.MISMATCH;
        return EvidenceResult.of(EvidenceType.ACADEMIC_RECORD, status, trust,
                "compared with the trusted record", details);
    }

    private void replace(List<EvidenceResult> results, EvidenceResult replacement) {
        results.removeIf(result -> result.type() == replacement.type());
        results.add(replacement);
    }

    private EvidenceContext issuerContext(boolean hasRecord, String channel) {
        TrustedRecord trusted = hasRecord
                ? new TrustedRecord("21CS001", "Arun Kumar", "B.E. Computer Science",
                        "Computer Science", "8.80", 2025, "DIT-2025-0001", "DIT",
                        "Demo Institute of Technology", channel)
                : null;
        return new EvidenceContext(ExtractedFields.empty(), "PDF_TEXT", "text", null,
                "abc123", "uploads/test.pdf", trusted, "DIT", "Demo Institute of Technology",
                channel, false, 0);
    }
}
