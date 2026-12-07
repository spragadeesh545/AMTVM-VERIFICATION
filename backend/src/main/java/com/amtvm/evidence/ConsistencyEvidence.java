package com.amtvm.evidence;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.amtvm.extraction.ExtractedFields;

/**
 * Evidence source 7: internal consistency of the printed fields.
 *
 * <p>This checks the document against itself, with no external reference. It can
 * catch edits that a record comparison would miss when no trusted record exists:
 * a CGPA of 12.5, a passing year before admission, or a certificate ID that does
 * not belong to the claimed institution.</p>
 */
@Component
public class ConsistencyEvidence implements EvidenceModule {

    private static final int TOTAL_CHECKS = 8;

    @Override
    public EvidenceType type() {
        return EvidenceType.CONSISTENCY;
    }

    @Override
    public EvidenceResult evaluate(EvidenceContext context) {
        ExtractedFields fields = context.fields() == null ? ExtractedFields.empty() : context.fields();
        List<Check> checks = new ArrayList<>();

        String register = fields.registerNumber();
        boolean registerOk = register != null && register.toUpperCase().matches("\\d{2}[A-Z]{2}\\d{3}");
        checks.add(new Check("registerNumberFormat", registerOk,
                registerOk ? register : "missing or unexpected format"));

        String name = fields.studentName();
        boolean nameOk = name != null && name.trim().split("\\s+").length >= 2;
        checks.add(new Check("studentNamePlausible", nameOk, nameOk ? name : "missing or single word"));

        boolean courseOk = notBlank(fields.course());
        checks.add(new Check("coursePresent", courseOk, courseOk ? fields.course() : "missing"));

        boolean departmentOk = notBlank(fields.department());
        checks.add(new Check("departmentPresent", departmentOk, departmentOk ? fields.department() : "missing"));

        Double cgpa = parseDouble(fields.cgpa());
        boolean cgpaOk = cgpa != null && cgpa >= 0.0 && cgpa <= 10.0;
        checks.add(new Check("cgpaInRange", cgpaOk, cgpaOk ? String.valueOf(cgpa) : "missing or outside 0-10"));

        Integer year = parseInt(fields.passingYear());
        int currentYear = LocalDate.now().getYear();
        boolean yearOk = year != null && year >= 1980 && year <= currentYear + 1;
        checks.add(new Check("passingYearInRange", yearOk,
                yearOk ? String.valueOf(year) : "missing or implausible"));

        boolean gapOk = false;
        String gapNote = "not enough data";
        if (registerOk && year != null) {
            int admissionYear = 2000 + Integer.parseInt(register.substring(0, 2));
            int gap = year - admissionYear;
            gapOk = gap >= 1 && gap <= 6;
            gapNote = "admission " + admissionYear + ", passing " + year + ", gap " + gap;
        }
        checks.add(new Check("yearMatchesRegisterNumber", gapOk, gapNote));

        String certificateId = fields.certificateId();
        String institutionCode = context.institutionCode();
        boolean certificateIdOk;
        if (certificateId == null || certificateId.isBlank()) {
            certificateIdOk = false;
        } else if (institutionCode != null && !institutionCode.isBlank()) {
            certificateIdOk = certificateId.toUpperCase().startsWith(institutionCode.toUpperCase());
        } else {
            certificateIdOk = true;
        }
        checks.add(new Check("certificateIdMatchesIssuer", certificateIdOk,
                certificateId == null ? "missing" : certificateId));

        long passed = checks.stream().filter(Check::passed).count();
        double score = round((double) passed / TOTAL_CHECKS);

        Map<String, Object> details = new LinkedHashMap<>();
        for (Check check : checks) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("passed", check.passed());
            entry.put("value", check.note());
            details.put(check.name(), entry);
        }
        details.put("checksPassed", passed);
        details.put("checksTotal", TOTAL_CHECKS);

        EvidenceStatus status;
        String explanation;
        if (passed == TOTAL_CHECKS) {
            status = EvidenceStatus.VALID;
            explanation = "All " + TOTAL_CHECKS + " internal consistency checks passed.";
        } else {
            List<String> failed = checks.stream()
                    .filter(check -> !check.passed())
                    .map(check -> check.name() + " (" + check.note() + ")")
                    .toList();
            status = passed >= 5 ? EvidenceStatus.PARTIAL_MATCH : EvidenceStatus.INVALID;
            explanation = "Failed " + (TOTAL_CHECKS - passed) + " of " + TOTAL_CHECKS
                    + " consistency checks: " + String.join("; ", failed) + ".";
        }

        return EvidenceResult.of(type(), status, score, explanation, details);
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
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

    private record Check(String name, boolean passed, String note) {
    }
}
