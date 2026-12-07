package com.amtvm.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class EvaluationCalculatorTest {

    private final EvaluationCalculator calculator = new EvaluationCalculator();
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 7, 10, 0);

    @Test
    void countsBinaryOutcomesAndExcludesUnverifiableFromBinaryMetrics() {
        List<CaseOutcome> outcomes = List.of(
                outcome("G1", Expected.GENUINE, "VERIFIED", Map.of()),
                outcome("G2", Expected.GENUINE, "REQUIRES_MANUAL_REVIEW", Map.of()),
                outcome("F1", Expected.FRAUDULENT, "SUSPICIOUS", Map.of()),
                outcome("F2", Expected.FRAUDULENT, "VERIFIED", Map.of()),
                outcome("U1", Expected.UNVERIFIABLE, "INCONCLUSIVE", Map.of()));

        EvaluationReport report = calculator.calculate(outcomes, now);
        Metrics metrics = report.amtvm();

        assertEquals(1, metrics.truePositive());
        assertEquals(1, metrics.falsePositive());
        assertEquals(1, metrics.trueNegative());
        assertEquals(1, metrics.falseNegative());
        assertEquals(0.50, metrics.precision(), 0.0001);
        assertEquals(0.50, metrics.recall(), 0.0001);
        assertEquals(0.50, metrics.f1(), 0.0001);
        assertEquals(0.50, metrics.accuracy(), 0.0001);
        assertEquals(0.50, metrics.falseAcceptRate(), 0.0001);
        assertEquals(0.50, metrics.falseRejectRate(), 0.0001);

        assertEquals(3, report.threeClassCorrect());
        assertEquals(5, report.threeClassTotal());
        assertEquals(1, report.confusion()[Expected.GENUINE.ordinal()][Predicted.ACCEPT.ordinal()]);
        assertEquals(1, report.confusion()[Expected.GENUINE.ordinal()][Predicted.REJECT.ordinal()]);
        assertEquals(1, report.confusion()[Expected.FRAUDULENT.ordinal()][Predicted.ACCEPT.ordinal()]);
        assertEquals(1, report.confusion()[Expected.FRAUDULENT.ordinal()][Predicted.REJECT.ordinal()]);
        assertEquals(1, report.confusion()[Expected.UNVERIFIABLE.ordinal()][Predicted.UNVERIFIABLE.ordinal()]);
    }

    @Test
    void qrAndSignatureBaselineIsFooledByFieldTamperingAndPunishesMissingQr() {
        CaseOutcome forgedFields = outcome("F1", Expected.FRAUDULENT, "SUSPICIOUS", evidenceOf(
                "ACADEMIC_RECORD", ev(true, "PARTIAL_MATCH", 0.75),
                "QR_CODE", ev(true, "MATCH", 1.0),
                "SIGNATURE", ev(true, "VALID", 1.0)));
        CaseOutcome genuineNoQr = outcome("G1", Expected.GENUINE, "VERIFIED", evidenceOf(
                "ACADEMIC_RECORD", ev(true, "MATCH", 1.0),
                "QR_CODE", ev(false, "UNAVAILABLE", 0.0),
                "SIGNATURE", ev(false, "UNAVAILABLE", 0.0)));

        EvaluationReport report = calculator.calculate(List.of(forgedFields, genuineNoQr), now);
        Metrics baseline = report.baselines().get(Baseline.QR_AND_SIGNATURE);

        assertEquals(1, report.amtvm().truePositive());
        assertEquals(0, report.amtvm().falseNegative());
        assertEquals(1, report.amtvm().trueNegative());
        assertEquals(0, report.amtvm().falsePositive());

        assertEquals(0, baseline.truePositive());
        assertEquals(1, baseline.falseNegative());
        assertEquals(0, baseline.trueNegative());
        assertEquals(1, baseline.falsePositive());
    }

    @Test
    void weightedAverageBaselineAcceptsATamperedDocumentThatAmtvmRejects() {
        Map<String, EvidenceSnapshot> tamperedEvidence = evidenceOf(
                "ACADEMIC_RECORD", ev(true, "PARTIAL_MATCH", 0.75),
                "OCR_TEXT", ev(true, "VALID", 0.95),
                "QR_CODE", ev(true, "MATCH", 1.0),
                "SIGNATURE", ev(true, "VALID", 1.0),
                "HASH", ev(true, "VALID", 1.0),
                "DUPLICATE", ev(true, "MATCH", 1.0),
                "CONSISTENCY", ev(true, "VALID", 1.0));

        CaseOutcome tampered = outcome("F1", Expected.FRAUDULENT, "SUSPICIOUS", tamperedEvidence);
        CaseOutcome genuine = outcome("G1", Expected.GENUINE, "VERIFIED", evidenceOf(
                "ACADEMIC_RECORD", ev(true, "MATCH", 1.0),
                "OCR_TEXT", ev(true, "VALID", 0.95),
                "QR_CODE", ev(true, "MATCH", 1.0),
                "SIGNATURE", ev(true, "VALID", 1.0),
                "HASH", ev(true, "VALID", 1.0),
                "DUPLICATE", ev(true, "MATCH", 1.0),
                "CONSISTENCY", ev(true, "VALID", 1.0)));

        EvaluationReport report = calculator.calculate(List.of(tampered, genuine), now);
        Metrics average = report.baselines().get(Baseline.WEIGHTED_AVERAGE);

        assertEquals(1, report.amtvm().truePositive());
        assertEquals(1, report.amtvm().trueNegative());
        assertEquals(0, average.truePositive());
        assertEquals(1, average.falseNegative());
        assertEquals(1, average.trueNegative());
        assertEquals(0, average.falsePositive());
    }

    @Test
    void recordOnlyBaselineAcceptsAForgeWithABadSignature() {
        CaseOutcome forgedSignature = outcome("F1", Expected.FRAUDULENT, "SUSPICIOUS", evidenceOf(
                "ACADEMIC_RECORD", ev(true, "MATCH", 1.0),
                "QR_CODE", ev(true, "MATCH", 1.0),
                "SIGNATURE", ev(true, "INVALID", 0.0)));
        CaseOutcome genuine = outcome("G1", Expected.GENUINE, "VERIFIED", evidenceOf(
                "ACADEMIC_RECORD", ev(true, "MATCH", 1.0),
                "QR_CODE", ev(true, "MATCH", 1.0),
                "SIGNATURE", ev(true, "VALID", 1.0)));

        EvaluationReport report = calculator.calculate(List.of(forgedSignature, genuine), now);
        Metrics recordOnly = report.baselines().get(Baseline.RECORD_ONLY);
        Metrics qrOnly = report.baselines().get(Baseline.QR_AND_SIGNATURE);

        assertEquals(0, recordOnly.truePositive());
        assertEquals(1, recordOnly.falseNegative());
        assertEquals(1, qrOnly.truePositive());
        assertEquals(0, qrOnly.falseNegative());
    }

    @Test
    void decisionMappingTreatsBothReviewOutcomesAsRejections() {
        assertEquals(Predicted.ACCEPT, Predicted.fromDecision("VERIFIED"));
        assertEquals(Predicted.REJECT, Predicted.fromDecision("SUSPICIOUS"));
        assertEquals(Predicted.REJECT, Predicted.fromDecision("REQUIRES_MANUAL_REVIEW"));
        assertEquals(Predicted.UNVERIFIABLE, Predicted.fromDecision("INCONCLUSIVE"));
        assertEquals(Predicted.UNVERIFIABLE, Predicted.fromDecision(null));
    }

    @Test
    void unscoredCasesAreReportedButNotCounted() {
        EvaluationCase duplicate = new EvaluationCase(
                "B1", "duplicate.pdf", Expected.GENUINE, "duplicate", false, "policy case");
        CaseOutcome scored = outcome("G1", Expected.GENUINE, "VERIFIED", Map.of());
        CaseOutcome notScored = new CaseOutcome(
                duplicate, "REQUIRES_MANUAL_REVIEW", 0.8, 1.0, 1.0, "duplicate", 0, Map.of());

        EvaluationReport report = calculator.calculate(List.of(scored, notScored), now);

        assertEquals(2, report.outcomes().size());
        assertEquals(1, report.amtvm().total());
        assertEquals(1, report.threeClassTotal());
        assertEquals(1, report.threeClassCorrect());
    }

    @Test
    void emptyReportDoesNotDivideByZero() {
        EvaluationReport report = calculator.calculate(List.of(), now);

        assertEquals(0, report.amtvm().total());
        assertEquals(0.0, report.amtvm().accuracy(), 0.0001);
        assertEquals(0.0, report.amtvm().f1(), 0.0001);
        assertEquals(0.0, report.threeClassAccuracy(), 0.0001);
        assertTrue(report.outcomes().isEmpty());
    }

    private static CaseOutcome outcome(String id, Expected expected, String decision,
                                       Map<String, EvidenceSnapshot> evidence) {
        EvaluationCase testCase = new EvaluationCase(
                id, id + ".pdf", expected, "test case", true, "");
        return new CaseOutcome(testCase, decision, 0.9, 0.9, 1.0, "reason", 0, evidence);
    }

    private static EvidenceSnapshot ev(boolean available, String status, double trust) {
        return new EvidenceSnapshot(available, status, trust);
    }

    private static Map<String, EvidenceSnapshot> evidenceOf(Object... entries) {
        Map<String, EvidenceSnapshot> evidence = new LinkedHashMap<>();
        for (int i = 0; i < entries.length; i += 2) {
            evidence.put((String) entries[i], (EvidenceSnapshot) entries[i + 1]);
        }
        return evidence;
    }
}
