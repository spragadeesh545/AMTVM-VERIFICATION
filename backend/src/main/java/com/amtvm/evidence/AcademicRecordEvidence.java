package com.amtvm.evidence;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.amtvm.extraction.ExtractedFields;

/**
 * Evidence source 1: comparison against the institution's trusted record.
 *
 * <p>This is the strongest single signal, because it compares the document against
 * data the institution itself holds. When no record exists for the register number,
 * the source is unavailable rather than failed.</p>
 *
 * <p>Field weights reflect how hard each field is to forge convincingly and how
 * much it matters to an employer: CGPA and name carry the most weight.</p>
 */
@Component
public class AcademicRecordEvidence implements EvidenceModule {

    private static final double W_NAME = 0.25;
    private static final double W_CGPA = 0.25;
    private static final double W_COURSE = 0.20;
    private static final double W_DEPARTMENT = 0.15;
    private static final double W_YEAR = 0.15;

    @Override
    public EvidenceType type() {
        return EvidenceType.ACADEMIC_RECORD;
    }

    @Override
    public EvidenceResult evaluate(EvidenceContext context) {
        TrustedRecord record = context.trustedRecord();
        ExtractedFields fields = context.fields() == null ? ExtractedFields.empty() : context.fields();

        if (record == null) {
            String register = fields.registerNumber();
            String reason = (register == null || register.isBlank())
                    ? "No register number could be read, so no trusted record could be looked up."
                    : "No trusted academic record exists for register number " + register + ".";
            return EvidenceResult.unavailable(type(), reason);
        }

        Map<String, Object> details = new LinkedHashMap<>();
        List<String> differences = new ArrayList<>();

        double score = 0.0;
        score += compareText("studentName", fields.studentName(), record.studentName(), W_NAME, details, differences);
        score += compareCgpa(fields.cgpa(), record.cgpa(), W_CGPA, details, differences);
        score += compareText("course", fields.course(), record.course(), W_COURSE, details, differences);
        score += compareText("department", fields.department(), record.department(), W_DEPARTMENT, details, differences);
        score += compareYear(fields.passingYear(), record.passingYear(), W_YEAR, details, differences);

        EvidenceStatus status;
        String explanation;
        if (score >= 0.95) {
            status = EvidenceStatus.MATCH;
            explanation = "All compared fields agree with the trusted academic record.";
        } else if (score >= 0.60) {
            status = EvidenceStatus.PARTIAL_MATCH;
            explanation = "Some fields differ from the trusted record: " + String.join("; ", differences) + ".";
        } else {
            status = EvidenceStatus.MISMATCH;
            explanation = "The document contradicts the trusted record: " + String.join("; ", differences) + ".";
        }

        details.put("registerNumber", record.registerNumber());
        details.put("institutionCode", record.institutionCode());
        details.put("matchedWeight", round(score));

        return EvidenceResult.of(type(), status, score, explanation, details);
    }

    private double compareText(String field, String extracted, String trusted, double weight,
                               Map<String, Object> details, List<String> differences) {
        double similarity = TextMatch.similarity(extracted, trusted);
        put(details, field, extracted, trusted, similarity, weight);
        if (similarity < 0.95) {
            differences.add(describe(field, extracted, trusted));
        }
        return similarity * weight;
    }

    private double compareCgpa(String extracted, String trusted, double weight,
                               Map<String, Object> details, List<String> differences) {
        Double left = parseDouble(extracted);
        Double right = parseDouble(trusted);

        double similarity;
        if (left == null || right == null) {
            similarity = 0.0;
        } else {
            similarity = Math.abs(left - right) <= 0.01 ? 1.0 : 0.0;
        }

        put(details, "cgpa", extracted, trusted, similarity, weight);
        if (similarity < 0.95) {
            differences.add(describe("cgpa", extracted, trusted));
        }
        return similarity * weight;
    }

    private double compareYear(String extracted, Integer trusted, double weight,
                               Map<String, Object> details, List<String> differences) {
        Integer left = parseInt(extracted);
        double similarity = (left != null && trusted != null && left.equals(trusted)) ? 1.0 : 0.0;

        put(details, "passingYear", extracted, trusted == null ? null : String.valueOf(trusted), similarity, weight);
        if (similarity < 0.95) {
            differences.add(describe("passingYear", extracted, trusted == null ? null : String.valueOf(trusted)));
        }
        return similarity * weight;
    }

    private void put(Map<String, Object> details, String field, String extracted, String trusted,
                     double similarity, double weight) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("document", extracted);
        entry.put("record", trusted);
        entry.put("similarity", round(similarity));
        entry.put("weight", weight);
        details.put(field, entry);
    }

    private String describe(String field, String extracted, String trusted) {
        return field + " (document: " + orMissing(extracted) + ", record: " + orMissing(trusted) + ")";
    }

    private String orMissing(String value) {
        return value == null || value.isBlank() ? "not found" : value;
    }

    private Double parseDouble(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer parseInt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim().replaceAll("[^0-9]", ""));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
