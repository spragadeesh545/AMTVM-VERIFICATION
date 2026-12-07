package com.amtvm.evaluation;

/**
 * A compact copy of one evidence finding, enough for the baselines to reason over.
 */
public record EvidenceSnapshot(boolean available, String status, double trustValue) {

    public boolean usable() {
        return available && !"ERROR".equals(status);
    }
}
