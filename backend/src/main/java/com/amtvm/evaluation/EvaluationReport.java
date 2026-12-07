package com.amtvm.evaluation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Everything the results document needs, computed once from the observed outcomes.
 *
 * @param generatedAt      when the evaluation ran
 * @param outcomes         one row per case, in dataset order
 * @param amtvm            binary fraud-detection metrics for the full model
 * @param baselines        binary metrics for each comparison method
 * @param confusion        rows = expected class, columns = predicted class
 * @param threeClassCorrect cases whose predicted class matched the label
 * @param threeClassTotal   scored cases in the three-class comparison
 */
public record EvaluationReport(LocalDateTime generatedAt,
                               List<CaseOutcome> outcomes,
                               Metrics amtvm,
                               Map<Baseline, Metrics> baselines,
                               int[][] confusion,
                               int threeClassCorrect,
                               int threeClassTotal) {

    public EvaluationReport {
        outcomes = List.copyOf(outcomes);
        baselines = Map.copyOf(baselines);
    }

    public double threeClassAccuracy() {
        return threeClassTotal == 0 ? 0.0 : (double) threeClassCorrect / threeClassTotal;
    }
}
