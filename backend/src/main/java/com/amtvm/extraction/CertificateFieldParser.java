package com.amtvm.extraction;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Maps extracted text onto academic fields using labelled patterns.
 *
 * <p>The parser is deliberately tolerant: OCR adds noise, so each field has a
 * labelled pattern and a looser fallback. Anything not found stays {@code null},
 * which later stages treat as "evidence unavailable" rather than a mismatch.</p>
 */
@Component
public class CertificateFieldParser {

    private static final Pattern NAME = Pattern.compile(
            "(?im)^\\s*(?:student\\s*name|name\\s*of\\s*(?:the\\s*)?student|candidate\\s*name)\\s*[:\\-]\\s*(.+)$");
    private static final Pattern REGISTER = Pattern.compile(
            "(?im)^\\s*register\\s*(?:number|no\\.?|num)\\s*[:\\-]\\s*([A-Za-z0-9/\\-]+)");
    private static final Pattern COURSE = Pattern.compile(
            "(?im)^\\s*(?:course|programme|program|degree)\\s*[:\\-]\\s*(.+)$");
    private static final Pattern DEPARTMENT = Pattern.compile(
            "(?im)^\\s*(?:department|branch|discipline)\\s*[:\\-]\\s*(.+)$");
    private static final Pattern CGPA = Pattern.compile(
            "(?im)^\\s*(?:cgpa|c\\.g\\.p\\.a\\.?|gpa)\\s*[:\\-]\\s*([0-9]{1,2}(?:\\.[0-9]{1,2})?)");
    private static final Pattern YEAR = Pattern.compile(
            "(?im)^\\s*(?:year\\s*of\\s*passing|passing\\s*year|year\\s*of\\s*graduation)\\s*[:\\-]\\s*([0-9]{4})");
    private static final Pattern CERTIFICATE_ID = Pattern.compile(
            "(?im)^\\s*certificate\\s*(?:id|no\\.?|number)\\s*[:\\-]\\s*([A-Za-z0-9\\-]+)");

    // Fallbacks for unlabelled documents.
    private static final Pattern REGISTER_FALLBACK = Pattern.compile("\\b([0-9]{2}[A-Z]{2}[0-9]{3})\\b");
    private static final Pattern YEAR_FALLBACK = Pattern.compile("\\b(20[0-9]{2})\\b");

    public ExtractedFields parse(String text) {
        if (text == null || text.isBlank()) {
            return ExtractedFields.empty();
        }

        String normalised = text.replace('\r', '\n');

        return new ExtractedFields(
                firstGroup(normalised, NAME),
                coalesce(firstGroup(normalised, REGISTER), firstGroup(normalised, REGISTER_FALLBACK)),
                firstGroup(normalised, COURSE),
                firstGroup(normalised, DEPARTMENT),
                firstGroup(normalised, CGPA),
                coalesce(firstGroup(normalised, YEAR), firstGroup(normalised, YEAR_FALLBACK)),
                firstGroup(normalised, CERTIFICATE_ID));
    }

    private String firstGroup(String text, Pattern pattern) {
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            String value = matcher.group(1);
            if (value != null) {
                String cleaned = value.trim().replaceAll("\\s{2,}", " ");
                return cleaned.isEmpty() ? null : cleaned;
            }
        }
        return null;
    }

    private String coalesce(String preferred, String fallback) {
        return preferred != null ? preferred : fallback;
    }
}
