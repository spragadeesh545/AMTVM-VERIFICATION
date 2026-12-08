package com.amtvm.verification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DecisionSummaryTest {

    @Test
    @DisplayName("each decision is counted and reviewed rows are counted once")
    void countsEveryDecision() {
        List<VerificationSummary> rows = List.of(
                row("VERIFIED", true),
                row("VERIFIED", false),
                row("SUSPICIOUS", false),
                row("INCONCLUSIVE", true),
                row("REQUIRES_MANUAL_REVIEW", false));

        DecisionSummary summary = DecisionSummary.of(rows);

        assertEquals(5, summary.total());
        assertEquals(2, summary.verified());
        assertEquals(1, summary.suspicious());
        assertEquals(1, summary.inconclusive());
        assertEquals(1, summary.manualReview());
        assertEquals(2, summary.reviewed());
    }

    @Test
    @DisplayName("an empty history is all zeros")
    void emptyHistoryIsZero() {
        DecisionSummary summary = DecisionSummary.of(List.of());

        assertEquals(0, summary.total());
        assertEquals(0, summary.verified());
        assertEquals(0, summary.reviewed());
    }

    private static VerificationSummary row(String decision, boolean reviewed) {
        return new VerificationSummary(1L, 1L, "cert.pdf", "21CS001", "DIT", decision,
                0.9, 0.8, LocalDateTime.now(), reviewed, reviewed ? "looked at it" : null);
    }
}
