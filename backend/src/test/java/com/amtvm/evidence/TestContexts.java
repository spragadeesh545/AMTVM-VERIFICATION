package com.amtvm.evidence;

import com.amtvm.extraction.ExtractedFields;

/**
 * Small factory so each test only states the fields it cares about.
 */
final class TestContexts {

    private TestContexts() {
    }

    static EvidenceContext context(ExtractedFields fields) {
        return new EvidenceContext(fields, "PDF_TEXT", "certificate text", null,
                "abc123", "uploads/test.pdf", null, null, null, null, false, 0);
    }

    static EvidenceContext context(ExtractedFields fields, TrustedRecord record) {
        return new EvidenceContext(fields, "PDF_TEXT", "certificate text", null,
                "abc123", "uploads/test.pdf", record, record.institutionCode(),
                record.institutionName(), record.verificationChannel(), false, 0);
    }

    static EvidenceContext withQr(ExtractedFields fields, TrustedRecord record, QrPayload qr) {
        return new EvidenceContext(fields, "PDF_TEXT", "certificate text", qr,
                "abc123", "uploads/test.pdf", record,
                record == null ? null : record.institutionCode(),
                record == null ? null : record.institutionName(),
                record == null ? null : record.verificationChannel(), false, 0);
    }

    static TrustedRecord arunRecord() {
        return new TrustedRecord("21CS001", "Arun Kumar", "B.E. Computer Science",
                "Computer Science", "8.80", 2025, "DIT-2025-0001", "DIT",
                "Demo Institute of Technology", "API");
    }

    static ExtractedFields arunFields() {
        return new ExtractedFields("Arun Kumar", "21CS001", "B.E. Computer Science",
                "Computer Science", "8.80", "2025", "DIT-2025-0001");
    }
}
