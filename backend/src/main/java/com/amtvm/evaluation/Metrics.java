package com.amtvm.evaluation;

/**
 * Binary fraud-detection counts.
 *
 * <p>The positive class is <strong>fraudulent</strong>, because a false accept is the
 * dangerous error in certificate verification:</p>
 *
 * <ul>
 *   <li>{@code truePositive}  - a forged document was rejected.</li>
 *   <li>{@code falsePositive} - a genuine document was rejected.</li>
 *   <li>{@code trueNegative}  - a genuine document was accepted.</li>
 *   <li>{@code falseNegative} - a forged document was accepted (the serious failure).</li>
 * </ul>
 */
public record Metrics(int truePositive, int falsePositive, int trueNegative, int falseNegative) {

    public int total() {
        return truePositive + falsePositive + trueNegative + falseNegative;
    }

    public double precision() {
        return ratio(truePositive, truePositive + falsePositive);
    }

    public double recall() {
        return ratio(truePositive, truePositive + falseNegative);
    }

    public double f1() {
        double precision = precision();
        double recall = recall();
        return precision + recall == 0.0 ? 0.0 : (2.0 * precision * recall) / (precision + recall);
    }

    public double accuracy() {
        return ratio(truePositive + trueNegative, total());
    }

    /** Share of fraudulent documents that were wrongly accepted. */
    public double falseAcceptRate() {
        return ratio(falseNegative, falseNegative + truePositive);
    }

    /** Share of genuine documents that were wrongly rejected. */
    public double falseRejectRate() {
        return ratio(falsePositive, falsePositive + trueNegative);
    }

    private static double ratio(int numerator, int denominator) {
        return denominator == 0 ? 0.0 : (double) numerator / denominator;
    }
}
