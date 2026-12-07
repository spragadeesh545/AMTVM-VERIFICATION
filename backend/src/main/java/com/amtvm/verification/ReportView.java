package com.amtvm.verification;

import java.time.LocalDateTime;

/**
 * Metadata returned when a report is created.
 */
public record ReportView(String reference, String filename, LocalDateTime generatedAt) {
}
