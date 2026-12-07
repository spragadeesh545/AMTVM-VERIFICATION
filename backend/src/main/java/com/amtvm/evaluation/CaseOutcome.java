package com.amtvm.evaluation;

import java.util.Map;

/**
 * The observed result of one evaluation case.
 *
 * <p>This is the bridge between the live pipeline and the pure calculator: it holds
 * the decision the engine produced plus a small snapshot of every evidence finding,
 * so the baselines can be computed without touching the database or the engine.</p>
 */
public record CaseOutcome(EvaluationCase testCase,
                          String decision,
                          double score,
                          double confidence,
                          double coverage,
                          String reason,
                          int conflictCount,
                          Map<String, EvidenceSnapshot> evidence) {

    public Predicted predicted() {
        return Predicted.fromDecision(decision);
    }

    /** True when the observed class matches the labelled class. */
    public boolean correct() {
        return switch (testCase.expected()) {
            case GENUINE -> predicted() == Predicted.ACCEPT;
            case FRAUDULENT -> predicted() == Predicted.REJECT;
            case UNVERIFIABLE -> predicted() == Predicted.UNVERIFIABLE;
        };
    }
}
