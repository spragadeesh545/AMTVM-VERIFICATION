package com.amtvm.evidence;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.amtvm.extraction.ExtractedFields;

/**
 * Evidence source 2: quality of the extracted text.
 *
 * <p>This does not say whether the certificate is genuine. It says how much the
 * other evidence can be relied upon. A PDF with a clean text layer is more
 * trustworthy than a blurry scan read by OCR, even when the fields look the same.</p>
 */
@Component
public class OcrTextEvidence implements EvidenceModule {

    private static final double W_SOURCE = 0.45;
    private static final double W_COMPLETENESS = 0.40;
    private static final double W_LENGTH = 0.15;

    @Override
    public EvidenceType type() {
        return EvidenceType.OCR_TEXT;
    }

    @Override
    public EvidenceResult evaluate(EvidenceContext context) {
        String text = context.text() == null ? "" : context.text().trim();
        if (text.isEmpty()) {
            return EvidenceResult.unavailable(type(),
                    "No text could be extracted from this document, so its contents cannot be assessed.");
        }

        ExtractedFields fields = context.fields() == null ? ExtractedFields.empty() : context.fields();
        int found = countPresent(fields);

        double sourceQuality = switch (context.textSource() == null ? "" : context.textSource()) {
            case "PDF_TEXT" -> 1.0;
            case "OCR" -> 0.85;
            default -> 0.5;
        };
        double completeness = found / 7.0;
        double lengthFactor = Math.min(1.0, text.length() / 300.0);

        double score = (W_SOURCE * sourceQuality)
                + (W_COMPLETENESS * completeness)
                + (W_LENGTH * lengthFactor);
        score = round(score);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("textSource", context.textSource());
        details.put("characters", text.length());
        details.put("fieldsFound", found);
        details.put("fieldsTotal", 7);
        details.put("sourceQuality", sourceQuality);

        EvidenceStatus status = score >= 0.70 ? EvidenceStatus.VALID
                : score >= 0.45 ? EvidenceStatus.PARTIAL_MATCH
                : EvidenceStatus.INVALID;

        String explanation = switch (status) {
            case VALID -> "Text was read cleanly from the "
                    + describeSource(context.textSource()) + " and " + found + " of 7 fields were found.";
            case PARTIAL_MATCH -> "Text was readable but incomplete: " + found + " of 7 fields were found.";
            default -> "Text quality is poor; only " + found + " of 7 fields could be read.";
        };

        return EvidenceResult.of(type(), status, score, explanation, details);
    }

    private int countPresent(ExtractedFields fields) {
        int count = 0;
        if (notBlank(fields.studentName())) count++;
        if (notBlank(fields.registerNumber())) count++;
        if (notBlank(fields.course())) count++;
        if (notBlank(fields.department())) count++;
        if (notBlank(fields.cgpa())) count++;
        if (notBlank(fields.passingYear())) count++;
        if (notBlank(fields.certificateId())) count++;
        return count;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String describeSource(String source) {
        if ("PDF_TEXT".equals(source)) {
            return "PDF text layer";
        }
        if ("OCR".equals(source)) {
            return "OCR engine";
        }
        return "document";
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
