package com.amtvm.evaluation;

/**
 * The class a method actually predicted, reduced from its decision.
 *
 * <p>{@code SUSPICIOUS} and {@code REQUIRES_MANUAL_REVIEW} both mean "do not accept
 * automatically", so they share the {@link #REJECT} class. This keeps the comparison
 * between AMTVM and the simpler baselines fair.</p>
 */
public enum Predicted {

    ACCEPT,
    REJECT,
    UNVERIFIABLE;

    public static Predicted fromDecision(String decision) {
        if (decision == null) {
            return UNVERIFIABLE;
        }
        return switch (decision) {
            case "VERIFIED" -> ACCEPT;
            case "SUSPICIOUS", "REQUIRES_MANUAL_REVIEW" -> REJECT;
            default -> UNVERIFIABLE;
        };
    }

    public boolean accepted() {
        return this == ACCEPT;
    }
}
