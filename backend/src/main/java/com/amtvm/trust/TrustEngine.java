package com.amtvm.trust;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.amtvm.evidence.EvidenceContext;
import com.amtvm.evidence.EvidenceResult;
import com.amtvm.evidence.EvidenceStatus;
import com.amtvm.evidence.EvidenceType;

/**
 * The AMTVM trust engine.
 *
 * <p>It is a pure function of the evidence: it reads no database, calls no network,
 * looks at no clock. That is what makes every rule below unit-testable and what keeps
 * the model separate from the controllers and persistence code.</p>
 *
 * <p>The engine works in four steps:</p>
 * <ol>
 *   <li><b>Weight.</b> Each source starts with a fixed vote ({@link TrustWeights}).</li>
 *   <li><b>Adapt.</b> Unusable sources lose their vote and the rest are renormalised;
 *       text-derived sources lose weight when OCR quality is poor.</li>
 *   <li><b>Detect conflicts.</b> A contradiction in a decisive field caps the score,
 *       so agreement elsewhere cannot outvote a proven falsehood.</li>
 *   <li><b>Decide.</b> Score, confidence, coverage and conflicts map to one of four
 *       outcomes, in a fixed order of precedence.</li>
 * </ol>
 *
 * <p>Deliberately a plain class with no Spring, JPA or HTTP dependency: the service
 * wires it as a bean in {@code com.amtvm.common.TrustConfig}.</p>
 */
public class TrustEngine {

    public static final String MODEL_VERSION = "amtvm-1.0";

    /** One critical contradiction caps the score here, below the VERIFIED line. */
    private static final double CRITICAL_CAP = 0.45;
    private static final double MULTIPLE_CRITICAL_CAP = 0.25;
    /** A material but explainable disagreement caps the score here. */
    private static final double MAJOR_CAP = 0.70;
    /** A failed signature or a failed integrity check caps the score here. */
    private static final double HARD_FAIL_CAP = 0.20;
    /** A repeated file is a warning, not a contradiction. */
    private static final double DUPLICATE_PENALTY = 0.08;

    private static final double VERIFIED_SCORE = 0.85;
    private static final double VERIFIED_CONFIDENCE = 0.70;
    private static final double SUSPICIOUS_SCORE = 0.60;
    private static final double MIN_COVERAGE = 0.40;

    /** Fields whose disagreement is decisive: a number has no innocent typo. */
    private static final List<String> CRITICAL_FIELDS = List.of("cgpa", "passingYear");
    /** Fields whose disagreement a person must judge. */
    private static final List<String> MAJOR_FIELDS = List.of("studentName", "course", "department");

    private static final double FIELD_AGREEMENT = 0.95;
    private static final double NAME_CRITICAL_SIMILARITY = 0.50;

    public TrustVector evaluate(List<EvidenceResult> results, EvidenceContext context) {
        Map<EvidenceType, EvidenceResult> byType = new EnumMap<>(EvidenceType.class);
        for (EvidenceResult result : results) {
            if (result != null) {
                byType.put(result.type(), result);
            }
        }

        Map<EvidenceType, Double> weights = adaptWeights(byType);
        double totalWeight = weights.values().stream().mapToDouble(Double::doubleValue).sum();

        double availableWeight = 0.0;
        double weightedSum = 0.0;
        Map<EvidenceType, Double> trustValues = new EnumMap<>(EvidenceType.class);

        for (EvidenceType type : EvidenceType.values()) {
            double weight = weights.getOrDefault(type, 0.0);
            EvidenceResult result = byType.get(type);
            boolean usable = result != null && result.available() && result.status() != EvidenceStatus.ERROR;
            trustValues.put(type, usable ? result.trustValue() : 0.0);
            if (usable) {
                availableWeight += weight;
                weightedSum += weight * result.trustValue();
            }
        }

        double coverage = totalWeight <= 0.0 ? 0.0 : availableWeight / totalWeight;
        double score = availableWeight <= 0.0 ? 0.0 : weightedSum / availableWeight;

        Map<EvidenceType, Double> weightShare = new EnumMap<>(EvidenceType.class);
        if (availableWeight > 0.0) {
            for (EvidenceType type : EvidenceType.values()) {
                double weight = weights.getOrDefault(type, 0.0);
                EvidenceResult result = byType.get(type);
                boolean usable = result != null && result.available() && result.status() != EvidenceStatus.ERROR;
                weightShare.put(type, usable ? weight / availableWeight : 0.0);
            }
        }

        List<Conflict> conflicts = detectConflicts(byType);
        score = Math.min(score, capFor(conflicts));

        EvidenceResult duplicate = byType.get(EvidenceType.DUPLICATE);
        if (duplicate != null && duplicate.status() == EvidenceStatus.DUPLICATE_FOUND) {
            score = Math.max(0.0, score - DUPLICATE_PENALTY);
        }

        double confidence = coverage * agreementFactor(conflicts);
        boolean recordConfirmed = isRecordConfirmed(byType.get(EvidenceType.ACADEMIC_RECORD));

        Outcome outcome = decide(score, confidence, coverage, conflicts, recordConfirmed, context);

        return new TrustVector(
                round(score),
                round(confidence),
                outcome.decision(),
                outcome.reason(),
                round(coverage),
                recordConfirmed,
                conflicts,
                weightShare,
                trustValues);
    }

    // ------------------------------------------------------------------
    // Step 2: adaptive weights
    // ------------------------------------------------------------------

    private Map<EvidenceType, Double> adaptWeights(Map<EvidenceType, EvidenceResult> byType) {
        Map<EvidenceType, Double> weights = TrustWeights.base();

        EvidenceResult ocr = byType.get(EvidenceType.OCR_TEXT);
        double ocrTrust = (ocr != null && ocr.available()) ? ocr.trustValue() : 0.5;

        // The record and QR comparisons read fields that OCR produced. If the text was
        // read badly, those comparisons are less trustworthy, so their vote shrinks.
        double textFactor = 0.5 + (0.5 * ocrTrust);
        weights.computeIfPresent(EvidenceType.ACADEMIC_RECORD, (type, weight) -> weight * textFactor);
        weights.computeIfPresent(EvidenceType.QR_CODE, (type, weight) -> weight * textFactor);

        return weights;
    }

    // ------------------------------------------------------------------
    // Step 3: conflict detection
    // ------------------------------------------------------------------

    private List<Conflict> detectConflicts(Map<EvidenceType, EvidenceResult> byType) {
        List<Conflict> conflicts = new ArrayList<>();

        detectRecordConflicts(byType.get(EvidenceType.ACADEMIC_RECORD), conflicts);

        if (statusOf(byType, EvidenceType.SIGNATURE) == EvidenceStatus.INVALID) {
            conflicts.add(new Conflict("signature", Conflict.Severity.HARD_FAIL,
                    "The QR payload's signature does not match the issuer's key. The payload was not signed by the claimed issuer."));
        }

        if (statusOf(byType, EvidenceType.HASH) == EvidenceStatus.INVALID) {
            conflicts.add(new Conflict("hash", Conflict.Severity.HARD_FAIL,
                    "The stored file no longer matches its recorded SHA-256 fingerprint. The file changed after upload."));
        }

        if (statusOf(byType, EvidenceType.QR_CODE) == EvidenceStatus.MISMATCH) {
            conflicts.add(new Conflict("qrCode", Conflict.Severity.MAJOR,
                    "The QR code contradicts the document. The document was probably edited without regenerating the code."));
        }

        if (statusOf(byType, EvidenceType.CONSISTENCY) == EvidenceStatus.MISMATCH) {
            conflicts.add(new Conflict("consistency", Conflict.Severity.MAJOR,
                    "The certificate fields do not make sense together."));
        }

        // Strongest first: a failed proof, then a decisive contradiction, then a material one.
        conflicts.sort(Comparator.comparingInt(conflict -> switch (conflict.severity()) {
            case HARD_FAIL -> 0;
            case CRITICAL -> 1;
            case MAJOR -> 2;
        }));
        return conflicts;
    }

    private void detectRecordConflicts(EvidenceResult record, List<Conflict> conflicts) {
        if (record == null || !record.available()) {
            return;
        }

        Map<String, Object> details = record.details();
        List<String> fields = new ArrayList<>(CRITICAL_FIELDS);
        fields.addAll(MAJOR_FIELDS);

        for (String field : fields) {
            Object raw = details.get(field);
            if (!(raw instanceof Map<?, ?> entry)) {
                continue;
            }

            Object similarityValue = entry.get("similarity");
            double similarity = similarityValue instanceof Number number ? number.doubleValue() : 1.0;
            if (similarity >= FIELD_AGREEMENT) {
                continue;
            }

            String message = describeField(field, entry);
            if (CRITICAL_FIELDS.contains(field)) {
                conflicts.add(new Conflict(field, Conflict.Severity.CRITICAL, message));
            } else if ("studentName".equals(field) && similarity < NAME_CRITICAL_SIMILARITY) {
                // A completely different name is an identity contradiction, not a typo.
                conflicts.add(new Conflict(field, Conflict.Severity.CRITICAL, message));
            } else {
                conflicts.add(new Conflict(field, Conflict.Severity.MAJOR, message));
            }
        }
    }

    private String describeField(String field, Map<?, ?> entry) {
        return "The document's " + field + " (" + valueOf(entry.get("document"))
                + ") contradicts the trusted record (" + valueOf(entry.get("record")) + ").";
    }

    private double capFor(List<Conflict> conflicts) {
        long hardFails = conflicts.stream()
                .filter(conflict -> conflict.severity() == Conflict.Severity.HARD_FAIL)
                .count();
        long criticals = conflicts.stream()
                .filter(conflict -> conflict.severity() == Conflict.Severity.CRITICAL)
                .count();
        long majors = conflicts.stream()
                .filter(conflict -> conflict.severity() == Conflict.Severity.MAJOR)
                .count();

        if (hardFails > 0) {
            return HARD_FAIL_CAP;
        }
        if (criticals >= 2) {
            return MULTIPLE_CRITICAL_CAP;
        }
        if (criticals == 1) {
            return CRITICAL_CAP;
        }
        if (majors > 0) {
            return MAJOR_CAP;
        }
        return 1.0;
    }

    private double agreementFactor(List<Conflict> conflicts) {
        if (conflicts.isEmpty()) {
            return 1.0;
        }
        return conflicts.size() == 1 ? 0.70 : 0.50;
    }

    private boolean isRecordConfirmed(EvidenceResult record) {
        return record != null
                && record.available()
                && record.status() == EvidenceStatus.MATCH;
    }

    // ------------------------------------------------------------------
    // Step 4: decision, in fixed order of precedence
    // ------------------------------------------------------------------

    private Outcome decide(double score, double confidence, double coverage,
                           List<Conflict> conflicts, boolean recordConfirmed,
                           EvidenceContext context) {

        boolean hardFail = conflicts.stream()
                .anyMatch(conflict -> conflict.severity() == Conflict.Severity.HARD_FAIL);
        boolean critical = conflicts.stream()
                .anyMatch(conflict -> conflict.severity() == Conflict.Severity.CRITICAL);
        boolean major = conflicts.stream()
                .anyMatch(conflict -> conflict.severity() == Conflict.Severity.MAJOR);

        // A failed proof or a decisive falsehood is evidence of tampering on its own.
        if (hardFail) {
            return new Outcome(Decision.SUSPICIOUS, firstHardFail(conflicts));
        }
        if (critical) {
            return new Outcome(Decision.SUSPICIOUS, firstCritical(conflicts));
        }
        // A material disagreement could be a reading error, so a person must judge it.
        if (major) {
            return new Outcome(Decision.REQUIRES_MANUAL_REVIEW,
                    "The evidence mostly agrees, but " + conflicts.size()
                            + " point(s) need a person to judge before this can be accepted.");
        }

        if (issuerUnavailable(context)) {
            return new Outcome(Decision.INCONCLUSIVE,
                    "ISSUER VERIFICATION UNAVAILABLE - there is no trustworthy issuer source to confirm this certificate against, "
                            + "so authenticity cannot be established either way.");
        }

        // The issuer is known, but it holds no record for this certificate. Guessing
        // would mean inventing trusted data, so the honest answer is inconclusive.
        if (context.trustedRecord() == null) {
            return new Outcome(Decision.INCONCLUSIVE,
                    "NO TRUSTED RECORD - the issuer holds no record for this register number, "
                            + "so the certificate cannot be confirmed or rejected.");
        }

        if (coverage < MIN_COVERAGE) {
            return new Outcome(Decision.INCONCLUSIVE,
                    "Only " + percent(coverage) + " of the evidence could be collected, which is not enough to decide.");
        }

        if (score < SUSPICIOUS_SCORE) {
            return new Outcome(Decision.SUSPICIOUS,
                    "The combined evidence supports the certificate only weakly (" + percent(score) + ").");
        }

        if (score >= VERIFIED_SCORE && confidence >= VERIFIED_CONFIDENCE && recordConfirmed) {
            return new Outcome(Decision.VERIFIED,
                    "The institution's own record confirms the certificate, the checks agree, and "
                            + percent(coverage) + " of the evidence was usable.");
        }

        if (!recordConfirmed) {
            return new Outcome(Decision.REQUIRES_MANUAL_REVIEW,
                    "No trusted academic record confirmed the document, so a person must check it against the issuer.");
        }

        return new Outcome(Decision.REQUIRES_MANUAL_REVIEW,
                "The evidence is mixed (score " + percent(score) + ", confidence "
                        + percent(confidence) + "), so a person must decide.");
    }

    private boolean issuerUnavailable(EvidenceContext context) {
        if (context == null) {
            return true;
        }
        String channel = context.verificationChannel();
        if ("NONE".equalsIgnoreCase(channel)) {
            return true;
        }
        // No trusted record and no issuer known at all: nothing to confirm against.
        return context.trustedRecord() == null && (channel == null || channel.isBlank());
    }

    private String firstHardFail(List<Conflict> conflicts) {
        return conflicts.stream()
                .filter(conflict -> conflict.severity() == Conflict.Severity.HARD_FAIL)
                .map(Conflict::message)
                .findFirst()
                .orElse("A cryptographic or integrity check failed.");
    }

    private String firstCritical(List<Conflict> conflicts) {
        return conflicts.stream()
                .filter(conflict -> conflict.severity() == Conflict.Severity.CRITICAL)
                .map(Conflict::message)
                .findFirst()
                .orElse("A decisive field contradicts the trusted record.");
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private EvidenceStatus statusOf(Map<EvidenceType, EvidenceResult> byType, EvidenceType type) {
        EvidenceResult result = byType.get(type);
        return result == null ? null : result.status();
    }

    private String valueOf(Object value) {
        return value == null || String.valueOf(value).isBlank() ? "not found" : String.valueOf(value);
    }

    private String percent(double value) {
        return Math.round(value * 100.0) + "%";
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }

    /** Internal pair so the decision and its reason are produced together. */
    private record Outcome(Decision decision, String reason) {
    }
}
