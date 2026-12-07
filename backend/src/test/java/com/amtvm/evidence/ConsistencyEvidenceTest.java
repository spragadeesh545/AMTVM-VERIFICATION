package com.amtvm.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.amtvm.extraction.ExtractedFields;

class ConsistencyEvidenceTest {

    private final ConsistencyEvidence module = new ConsistencyEvidence();

    @Test
    @DisplayName("a well-formed certificate passes every check")
    void allChecksPass() {
        EvidenceResult result = module.evaluate(TestContexts.context(TestContexts.arunFields()));

        assertEquals(EvidenceStatus.VALID, result.status());
        assertEquals(1.0, result.trustValue(), 0.0001);
    }

    @Test
    @DisplayName("an impossible CGPA is rejected")
    void cgpaOutOfRange() {
        ExtractedFields fields = new ExtractedFields("Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "12.50", "2025", "DIT-2025-0001");

        EvidenceResult result = module.evaluate(TestContexts.context(fields));

        assertTrue(result.trustValue() < 1.0);
        assertTrue(result.explanation().contains("cgpaInRange"), result.explanation());
    }

    @Test
    @DisplayName("a passing year that does not fit the register number is flagged")
    void yearDoesNotMatchRegisterNumber() {
        ExtractedFields fields = new ExtractedFields("Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2019", "DIT-2025-0001");

        EvidenceResult result = module.evaluate(TestContexts.context(fields));

        assertTrue(result.trustValue() < 1.0);
        assertTrue(result.explanation().contains("yearMatchesRegisterNumber"), result.explanation());
    }

    @Test
    @DisplayName("a certificate ID from another issuer is flagged")
    void certificateIdFromAnotherIssuer() {
        ExtractedFields fields = new ExtractedFields("Arun Kumar", "21CS001",
                "B.E. Computer Science", "Computer Science", "8.80", "2025", "XYZ-9999");

        EvidenceContext context = new EvidenceContext(fields, "PDF_TEXT", "text", null,
                "abc", "uploads/test.pdf", null, "DIT", "Demo Institute of Technology", "API", false, 0);

        EvidenceResult result = module.evaluate(context);

        assertTrue(result.trustValue() < 1.0);
        assertTrue(result.explanation().contains("certificateIdMatchesIssuer"), result.explanation());
    }
}
