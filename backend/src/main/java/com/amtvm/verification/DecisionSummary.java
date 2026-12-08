package com.amtvm.verification;

import java.util.List;

/**
 * Counts of the verifications visible to the signed-in user.
 *
 * <p>For a verifier this is their own history; for an administrator it is every
 * run. It is computed from the same list the history page shows, so the numbers and
 * the table can never disagree.</p>
 */
public record DecisionSummary(long total,
                              long verified,
                              long suspicious,
                              long inconclusive,
                              long manualReview,
                              long reviewed) {

    public static DecisionSummary of(List<VerificationSummary> rows) {
        long verified = 0;
        long suspicious = 0;
        long inconclusive = 0;
        long manualReview = 0;
        long reviewed = 0;

        for (VerificationSummary row : rows) {
            String decision = row.decision();
            if (decision == null) {
                continue;
            }
            switch (decision) {
                case "VERIFIED" -> verified++;
                case "SUSPICIOUS" -> suspicious++;
                case "INCONCLUSIVE" -> inconclusive++;
                case "REQUIRES_MANUAL_REVIEW" -> manualReview++;
                default -> {
                    // Unknown values are counted in the total but not in a bucket.
                }
            }
            if (row.reviewed()) {
                reviewed++;
            }
        }

        return new DecisionSummary(rows.size(), verified, suspicious, inconclusive,
                manualReview, reviewed);
    }
}
