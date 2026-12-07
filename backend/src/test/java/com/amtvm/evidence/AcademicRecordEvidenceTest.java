package com.amtvm.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.amtvm.extraction.ExtractedFields;

class AcademicRecordEvidenceTest {

    private final AcademicRecordEvidence module = new AcademicRecordEvidence();

    @Test
    @DisplayName("a document matching the trusted record scores 1.0")
    void allFieldsMatch() {
        EvidenceResult result = module.evaluate(
                TestContexts.context(TestContexts.arunFields(), TestContexts.arunRecord()));

        assertTrue(result.available());
        assertEquals(EvidenceStatus.MATCH, result.status());
        assertEquals(1.0, result.trustValue(), 0.0001);
    }

    @Test
    @DisplayName("a tampered CGPA is detected as a mismatch")
    void tamperedCgpa() {
        ExtractedFields tampered = new ExtractedFields("Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.90", "2025", "DIT-2025-0001");

        EvidenceResult result = module.evaluate(
                TestContexts.context(tampered, TestContexts.arunRecord()));

        assertTrue(result.available());
        assertTrue(result.status() == EvidenceStatus.PARTIAL_MATCH
                        || result.status() == EvidenceStatus.MISMATCH,
                "expected a negative status, got " + result.status());
        assertTrue(result.trustValue() < 1.0);
        assertTrue(result.explanation().contains("cgpa"), result.explanation());
    }

    @Test
    @DisplayName("a tampered name lowers the score")
    void tamperedName() {
        ExtractedFields tampered = new ExtractedFields("Arun Kumaar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2025", "DIT-2025-0001");

        EvidenceResult result = module.evaluate(
                TestContexts.context(tampered, TestContexts.arunRecord()));

        assertTrue(result.trustValue() < 1.0);
    }

    @Test
    @DisplayName("no trusted record means unavailable, not fraud")
    void noRecord() {
        EvidenceResult result = module.evaluate(TestContexts.context(TestContexts.arunFields()));

        assertFalse(result.available());
        assertEquals(EvidenceStatus.UNAVAILABLE, result.status());
        assertEquals(0.0, result.trustValue(), 0.0001);
    }
}
