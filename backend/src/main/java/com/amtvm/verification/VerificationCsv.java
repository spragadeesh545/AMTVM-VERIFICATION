package com.amtvm.verification;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Renders verification history as CSV for a spreadsheet.
 *
 * <p>Plain text and pure: no database, no clock, no HTTP, so the escaping can be
 * unit tested. The caller adds the UTF-8 marker that helps Excel open the file.</p>
 */
public final class VerificationCsv {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private VerificationCsv() {
    }

    public static String render(List<VerificationSummary> rows) {
        StringBuilder text = new StringBuilder();
        text.append("When,Request ID,File,Register number,Institution,Decision,Score,Confidence,Reviewed,Review note\n");

        for (VerificationSummary row : rows) {
            text.append(cell(row.createdAt() == null ? "" : row.createdAt().format(STAMP))).append(',');
            text.append(row.requestId()).append(',');
            text.append(cell(row.originalFilename())).append(',');
            text.append(cell(row.registerNumber())).append(',');
            text.append(cell(row.institutionCode())).append(',');
            text.append(cell(row.decision())).append(',');
            text.append(number(row.trustScore())).append(',');
            text.append(number(row.confidence())).append(',');
            text.append(row.reviewed() ? "YES" : "NO").append(',');
            text.append(cell(row.reviewNote())).append('\n');
        }
        return text.toString();
    }

    /** Quotes a value when it contains a comma, quote or line break; doubles quotes. */
    static String cell(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }

    private static String number(Double value) {
        return value == null ? "" : String.format(Locale.ROOT, "%.2f", value);
    }
}
