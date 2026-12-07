package com.amtvm.evaluation;

import java.util.Locale;

/**
 * Renders the per-case results as CSV for spreadsheet inspection.
 */
public final class EvaluationCsv {

    private EvaluationCsv() {
    }

    public static String render(EvaluationReport report) {
        StringBuilder text = new StringBuilder();
        text.append("id,file,category,expected,decision,score,confidence,coverage,conflicts,scored,correct\n");

        for (CaseOutcome outcome : report.outcomes()) {
            EvaluationCase testCase = outcome.testCase();
            text.append(quote(testCase.id())).append(',')
                    .append(quote(testCase.filename())).append(',')
                    .append(quote(testCase.category())).append(',')
                    .append(testCase.expected()).append(',')
                    .append(outcome.decision()).append(',')
                    .append(number(outcome.score())).append(',')
                    .append(number(outcome.confidence())).append(',')
                    .append(number(outcome.coverage())).append(',')
                    .append(outcome.conflictCount()).append(',')
                    .append(testCase.scored()).append(',')
                    .append(testCase.scored() ? outcome.correct() : "")
                    .append('\n');
        }

        return text.toString();
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private static String quote(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
