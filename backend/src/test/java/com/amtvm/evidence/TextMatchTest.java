package com.amtvm.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TextMatchTest {

    @Test
    @DisplayName("identical text matches exactly")
    void exactMatch() {
        assertEquals(1.0, TextMatch.similarity("Arun Kumar", "Arun Kumar"));
    }

    @Test
    @DisplayName("case and punctuation are ignored")
    void normalisation() {
        assertEquals(1.0, TextMatch.similarity("B.E. Computer Science", "b e computer science"));
    }

    @Test
    @DisplayName("a single OCR character error is only a partial match")
    void singleEditIsPartial() {
        double score = TextMatch.similarity("Arun Kumaar", "Arun Kumar");
        assertTrue(score > 0.0 && score < 1.0, "expected a partial score, got " + score);
    }

    @Test
    @DisplayName("unrelated text scores zero")
    void unrelated() {
        assertEquals(0.0, TextMatch.similarity("Mechanical Engineering", "Arun Kumar"));
    }

    @Test
    @DisplayName("missing values never score above zero")
    void missingValues() {
        assertEquals(0.0, TextMatch.similarity(null, "Arun Kumar"));
        assertEquals(0.0, TextMatch.similarity("", "Arun Kumar"));
    }
}
