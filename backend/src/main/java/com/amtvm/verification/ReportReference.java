package com.amtvm.verification;

/**
 * Builds the human-readable report reference, e.g. {@code AMTVM-2026-000042}.
 *
 * <p>One report exists per verification request, so the request id is enough to
 * make the reference unique. The year makes it readable in a filing cabinet.</p>
 */
final class ReportReference {

    private ReportReference() {
    }

    static String of(Long requestId, int year) {
        return String.format("AMTVM-%04d-%06d", year, requestId);
    }
}
