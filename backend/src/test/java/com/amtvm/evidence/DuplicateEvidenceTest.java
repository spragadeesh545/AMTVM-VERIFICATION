package com.amtvm.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DuplicateEvidenceTest {

    private final DuplicateEvidence module = new DuplicateEvidence();

    @Test
    @DisplayName("a first-time upload is not a duplicate")
    void firstUpload() {
        EvidenceContext context = new EvidenceContext(TestContexts.arunFields(), "PDF_TEXT", "text",
                null, "abc", "uploads/a.pdf", null, null, null, null, false, 0);

        EvidenceResult result = module.evaluate(context);

        assertEquals(EvidenceStatus.MATCH, result.status());
        assertEquals(1.0, result.trustValue(), 0.0001);
    }

    @Test
    @DisplayName("a repeated file is flagged with low trust")
    void repeatedFile() {
        EvidenceContext context = new EvidenceContext(TestContexts.arunFields(), "PDF_TEXT", "text",
                null, "abc", "uploads/a.pdf", null, null, null, null, true, 2);

        EvidenceResult result = module.evaluate(context);

        assertEquals(EvidenceStatus.DUPLICATE_FOUND, result.status());
        assertEquals(0.2, result.trustValue(), 0.0001);
        assertFalse(result.explanation().isBlank());
    }
}
