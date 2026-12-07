package com.amtvm.evaluation;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Turns observed outcomes into metrics. Pure: no database, no clock, no HTTP.
 *
 * <p>Keeping the arithmetic here means the metric definitions can be unit tested
 * independently of the live verification pipeline.</p>
 */
public class EvaluationCalculator {

    /**
     * @param outcomes    observed results, including behaviour-only cases
     * @param generatedAt timestamp to record in the report
     */
    public EvaluationReport calculate(List<CaseOutcome> outcomes, LocalDateTime generatedAt) {
        List<CaseOutcome> binary = outcomes.stream()
                .filter(outcome -> outcome.testCase().scored())
                .filter(outcome -> outcome.testCase().expected() != Expected.UNVERIFIABLE)
                .toList();

        Metrics amtvm = metrics(binary, CaseOutcome::predicted);

        Map<Baseline, Metrics> baselines = new EnumMap<>(Baseline.class);
        for (Baseline baseline : Baseline.values()) {
            baselines.put(baseline, metrics(binary, baseline::predict));
        }

        int[][] confusion = new int[Expected.values().length][Predicted.values().length];
        int correct = 0;
        int total = 0;

        for (CaseOutcome outcome : outcomes) {
            if (!outcome.testCase().scored()) {
                continue;
            }
            confusion[outcome.testCase().expected().ordinal()][outcome.predicted().ordinal()]++;
            total++;
            if (outcome.correct()) {
                correct++;
            }
        }

        return new EvaluationReport(generatedAt, outcomes, amtvm, baselines,
                confusion, correct, total);
    }

    private Metrics metrics(List<CaseOutcome> cases, Function<CaseOutcome, Predicted> predictor) {
        int truePositive = 0;
        int falsePositive = 0;
        int trueNegative = 0;
        int falseNegative = 0;

        for (CaseOutcome outcome : cases) {
            boolean accepted = predictor.apply(outcome) == Predicted.ACCEPT;

            if (outcome.testCase().expected() == Expected.FRAUDULENT) {
                if (accepted) {
                    falseNegative++;
                } else {
                    truePositive++;
                }
            } else {
                if (accepted) {
                    trueNegative++;
                } else {
                    falsePositive++;
                }
            }
        }

        return new Metrics(truePositive, falsePositive, trueNegative, falseNegative);
    }
}
