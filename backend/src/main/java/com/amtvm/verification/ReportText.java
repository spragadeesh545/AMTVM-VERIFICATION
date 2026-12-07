package com.amtvm.verification;

import java.util.ArrayList;
import java.util.List;

/**
 * Text helpers for the PDF report.
 *
 * <p>The report uses the standard PDF fonts, which only cover plain ASCII. Values
 * are therefore sanitised before they are written, so an unusual character in a
 * student name can never break report generation.</p>
 */
final class ReportText {

    private ReportText() {
    }

    /** Keeps printable ASCII and replaces everything else with {@code ?}. */
    static String safe(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder(value.length());
        for (char character : value.toCharArray()) {
            if (character == '\n' || character == '\r' || character == '\t') {
                builder.append(' ');
            } else if (character >= 32 && character <= 126) {
                builder.append(character);
            } else {
                builder.append('?');
            }
        }
        return builder.toString();
    }

    /** Word-wraps text to {@code width} characters, keeping explicit line breaks. */
    static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return lines;
        }
        for (String paragraph : text.split("\\R")) {
            StringBuilder current = new StringBuilder();
            for (String word : safe(paragraph).trim().split("\\s+")) {
                if (word.isEmpty()) {
                    continue;
                }
                if (current.length() == 0) {
                    current.append(word);
                } else if (current.length() + 1 + word.length() <= width) {
                    current.append(' ').append(word);
                } else {
                    lines.add(current.toString());
                    current.setLength(0);
                    current.append(word);
                }
            }
            if (current.length() > 0) {
                lines.add(current.toString());
            }
        }
        return lines;
    }
}
