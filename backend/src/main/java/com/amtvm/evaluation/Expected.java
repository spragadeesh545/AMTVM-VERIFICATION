package com.amtvm.evaluation;

/**
 * The ground-truth class of one evaluation case.
 *
 * <p>The classes describe what a correct system should conclude, not what any
 * particular method is expected to output.</p>
 */
public enum Expected {

    /** A genuine certificate: the correct outcome is to accept it. */
    GENUINE("should be accepted"),

    /** A forged or altered certificate: the correct outcome is to reject it. */
    FRAUDULENT("should be rejected"),

    /** A document that cannot be confirmed either way: the correct outcome is inconclusive. */
    UNVERIFIABLE("cannot be confirmed");

    private final String description;

    Expected(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
