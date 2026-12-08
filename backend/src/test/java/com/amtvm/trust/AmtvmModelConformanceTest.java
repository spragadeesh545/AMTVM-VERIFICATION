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

/**
 * Conformance suite for the published AMTVM model (docs/amtvm-model.md).
 *
 * <p>Each test corresponds to one numbered rule in that document. If a constant or a
 * rule changes, this suite must change with it. Together with {@code TrustEngineTest}
 * it is the executable form of the model specification.</p>
 */
class AmtvmModelConformanceTest {

    private final TrustEngine engine = new TrustEngine();

    // ------------------------------------------------------------------
    // M1 - base weights
    // ------------------------------------------------------------------

    @Test
    @DisplayName("M1: the seven base weights match the model and sum to one")
    void baseWeightsMatchModel() {
        Map<EvidenceType, Double> weights = TrustWeights.base();

        assertEquals(0.30, weights.get(EvidenceType.ACADEMIC_RECORD), 0.0001);
        assertEquals(0.15, weights.get(EvidenceType.SIGNATURE), 0.0001);
        assertEquals(0.13, weights.get(EvidenceType.CONSISTENCY), 0.0001);
        assertEquals(0.12, weights.get(EvidenceType.QR_CODE), 0.0001);
        assertEquals(0.10, weights.get(EvidenceType.HASH), 0.0001);
        assertEquals(0.10, weights.get(EvidenceType.OCR_TEXT), 0.0001);
        assertEquals(0.10, weights.get(EvidenceType.DUPLICATE), 0.0001);

        double total = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        assertEquals(1.0, total, 0.0001);
    }

    // ------------------------------------------------------------------
    // M2 - adaptive weights
    // ------------------------------------------------------------------

    @Test
    @DisplayName("M2: an unavailable source loses its vote and the rest renormalise")
    void unavailableSourceIsRemovedAndVotesRenormalise() {
        List<EvidenceResult> results = allPassing();
        replace(results, EvidenceResult.unavailable(EvidenceType.HASH, "file missing"));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(0.90, vector.coverage(), 0.0001);
        assertEquals(0.0, vector.weightShare().get(EvidenceType.HASH), 0.0001);
        assertTrue(vector.weightShare().get(EvidenceType.ACADEMIC_RECORD) > 0.30,
                "the record's share must grow when another source is missing");
        assertEquals(1.0, vector.weightShare().values().stream()
                .mapToDouble(Double::doubleValue).sum(), 0.0001);
        assertEquals(Decision.VERIFIED, vector.decision());
    }

    @Test
    @DisplayName("M2: poor OCR shrinks both the record and the QR vote")
    void poorOcrShrinksRecordAndQrVotes() {
        List<EvidenceResult> good = allPassing();
        List<EvidenceResult> poor = allPassing();
        replace(poor, withTrust(EvidenceType.OCR_TEXT, EvidenceStatus.PARTIAL_MATCH, 0.50));

        Map<EvidenceType, Double> goodShare = engine.evaluate(good, issuerContext(true, "API")).weightShare();
        Map<EvidenceType, Double> poorShare = engine.evaluate(poor, issuerContext(true, "API")).weightShare();

        assertTrue(poorShare.get(EvidenceType.ACADEMIC_RECORD) < goodShare.get(EvidenceType.ACADEMIC_RECORD));
        assertTrue(poorShare.get(EvidenceType.QR_CODE) < goodShare.get(EvidenceType.QR_CODE));
    }

    // ------------------------------------------------------------------
    // M3 - conflicts and caps
    // ------------------------------------------------------------------

    @Test
    @DisplayName("M3: two critical contradictions cap the score at 0.25")
    void twoCriticalConflictsCapAt025() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith(0.50, "cgpa", 0.0, "passingYear", 0.0));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(0.25, vector.score(), 0.0001);
        assertEquals(2, vector.conflicts().size());
        assertTrue(vector.conflicts().stream()
                .allMatch(conflict -> conflict.severity() == Conflict.Severity.CRITICAL));
        assertEquals(Decision.SUSPICIOUS, vector.decision());
    }

    @Test
    @DisplayName("M3: a failed SHA-256 check is a hard fail capped at 0.20")
    void invalidHashIsHardFailAt020() {
        List<EvidenceResult> results = allPassing();
        replace(results, withTrust(EvidenceType.HASH, EvidenceStatus.INVALID, 0.0));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(0.20, vector.score(), 0.0001);
        assertEquals(Conflict.Severity.HARD_FAIL, vector.conflicts().get(0).severity());
        assertEquals(Decision.SUSPICIOUS, vector.decision());
    }

    @Test
    @DisplayName("M3: a QR contradiction is a major conflict capped at 0.70")
    void qrMismatchIsMajorAt070() {
        List<EvidenceResult> results = allPassing();
        replace(results, withTrust(EvidenceType.QR_CODE, EvidenceStatus.MISMATCH, 0.0));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(0.70, vector.score(), 0.0001);
        assertEquals(Conflict.Severity.MAJOR, vector.conflicts().get(0).severity());
        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
    }

    @Test
    @DisplayName("M3: an inconsistent document is a major conflict capped at 0.70")
    void consistencyMismatchIsMajorAt070() {
        List<EvidenceResult> results = allPassing();
        replace(results, withTrust(EvidenceType.CONSISTENCY, EvidenceStatus.MISMATCH, 0.0));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(0.70, vector.score(), 0.0001);
        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
    }

    @Test
    @DisplayName("M3: a duplicate subtracts exactly 0.08 and adds no conflict")
    void duplicatePenaltyIs008() {
        List<EvidenceResult> results = allPassing();
        replace(results, withTrust(EvidenceType.DUPLICATE, EvidenceStatus.DUPLICATE_FOUND, 0.20));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(0.84, vector.score(), 0.0001);
        assertFalse(vector.hasConflicts());
        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
    }

    // ------------------------------------------------------------------
    // M4 - confidence
    // ------------------------------------------------------------------

    @Test
    @DisplayName("M4: one conflict multiplies confidence by 0.70")
    void oneConflictGives70PercentConfidence() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith(0.75, "cgpa", 0.0));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(1.0, vector.coverage(), 0.0001);
        assertEquals(0.70, vector.confidence(), 0.0001);
    }

    @Test
    @DisplayName("M4: two conflicts multiply confidence by 0.50")
    void twoConflictsGive50PercentConfidence() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith(0.50, "cgpa", 0.0, "passingYear", 0.0));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(1.0, vector.coverage(), 0.0001);
        assertEquals(0.50, vector.confidence(), 0.0001);
    }

    // ------------------------------------------------------------------
    // M5 - decision order
    // ------------------------------------------------------------------

    @Test
    @DisplayName("M5: a hard fail is reported before a critical contradiction")
    void hardFailOutranksCritical() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith(0.75, "cgpa", 0.0));
        replace(results, withTrust(EvidenceType.SIGNATURE, EvidenceStatus.INVALID, 0.0));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertEquals(Decision.SUSPICIOUS, vector.decision());
        assertEquals(Conflict.Severity.HARD_FAIL, vector.conflicts().get(0).severity());
        assertTrue(vector.reason().contains("signature"), vector.reason());
    }

    @Test
    @DisplayName("M5: a major conflict is reviewed before the issuer-unavailable rule")
    void majorConflictOutranksIssuerUnavailable() {
        List<EvidenceResult> results = allPassing();
        replace(results, recordWith(0.88, "studentName", 0.90));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "NONE"));

        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
        assertEquals(Conflict.Severity.MAJOR, vector.conflicts().get(0).severity());
    }

    @Test
    @DisplayName("M5: no usable evidence is INCONCLUSIVE with a zero score")
    void emptyEvidenceIsInconclusive() {
        TrustVector vector = engine.evaluate(List.of(), issuerContext(false, "API"));

        assertEquals(Decision.INCONCLUSIVE, vector.decision());
        assertEquals(0.0, vector.score(), 0.0001);
        assertEquals(0.0, vector.coverage(), 0.0001);
    }

    @Test
    @DisplayName("M5: a score below 0.60 is SUSPICIOUS even with no conflict")
    void weakUsableEvidenceIsSuspicious() {
        List<EvidenceResult> results = allPassing();
        for (EvidenceType type : EvidenceType.values()) {
            if (type != EvidenceType.ACADEMIC_RECORD) {
                replace(results, withTrust(type, statusFor(type), 0.30));
            }
        }

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertFalse(vector.hasConflicts());
        assertTrue(vector.score() < 0.60, "score was " + vector.score());
        assertEquals(Decision.SUSPICIOUS, vector.decision());
    }

    @Test
    @DisplayName("M5: VERIFIED requires the record to MATCH, not merely be available")
    void partialRecordMatchCannotVerify() {
        List<EvidenceResult> results = allPassing();
        replace(results, withTrust(EvidenceType.ACADEMIC_RECORD, EvidenceStatus.PARTIAL_MATCH, 0.88));

        TrustVector vector = engine.evaluate(results, issuerContext(true, "API"));

        assertNotEquals(Decision.VERIFIED, vector.decision());
        assertFalse(vector.recordConfirmed());
        assertEquals(Decision.REQUIRES_MANUAL_REVIEW, vector.decision());
    }

    // ------------------------------------------------------------------
    // Fixtures
    // ------------------------------------------------------------------

    private List<EvidenceResult> allPassing() {
        List<EvidenceResult> results = new ArrayList<>();
        results.add(recordWith(1.0));
        results.add(passing(EvidenceType.OCR_TEXT));
        results.add(passing(EvidenceType.QR_CODE));
        results.add(passing(EvidenceType.SIGNATURE));
        results.add(passing(EvidenceType.HASH));
        results.add(passing(EvidenceType.DUPLICATE));
        results.add(passing(EvidenceType.CONSISTENCY));
        return results;
    }

    private EvidenceResult passing(EvidenceType type) {
        return withTrust(type, statusFor(type), 1.0);
    }

    private EvidenceStatus statusFor(EvidenceType type) {
        return switch (type) {
            case ACADEMIC_RECORD, QR_CODE, DUPLICATE -> EvidenceStatus.MATCH;
            default -> EvidenceStatus.VALID;
        };
    }

    private EvidenceResult withTrust(EvidenceType type, EvidenceStatus status, double trust) {
        return EvidenceResult.of(type, status, trust, "conformance fixture", Map.of());
    }

    /** A record result with no field-level details. */
    private EvidenceResult recordWith(double trust) {
        EvidenceStatus status = trust >= 0.95 ? EvidenceStatus.MATCH
                : trust >= 0.60 ? EvidenceStatus.PARTIAL_MATCH : EvidenceStatus.MISMATCH;
        return EvidenceResult.of(EvidenceType.ACADEMIC_RECORD, status, trust,
                "compared with the trusted record", Map.of());
    }

    /**
     * A record result whose details carry the given field similarities, in pairs of
     * field name and similarity value.
     */
    private EvidenceResult recordWith(double trust, Object... fieldsAndSimilarities) {
        Map<String, Object> details = new LinkedHashMap<>();
        for (int i = 0; i < fieldsAndSimilarities.length; i += 2) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("document", "document value");
            entry.put("record", "record value");
            entry.put("similarity", fieldsAndSimilarities[i + 1]);
            entry.put("weight", 0.25);
            details.put((String) fieldsAndSimilarities[i], entry);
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
