package com.amtvm.trust;

/**
 * One contradiction found while combining the evidence.
 *
 * <p>A conflict is recorded separately from the score because a contradiction is a
 * fact, not an average. The engine uses the severity to cap the score, so a single
 * proven contradiction cannot be outvoted by several agreeing checks.</p>
 *
 * @param field    the field or check that contradicts
 * @param severity how decisive the contradiction is
 * @param message  one human-readable sentence for the report
 */
public record Conflict(String field, Severity severity, String message) {

    public enum Severity {

        /** A decisive fact is false (CGPA, passing year, register number, signature, file integrity). */
        CRITICAL,

        /** A material field disagrees but could be a reading error (name, course, department, QR). */
        MAJOR,

        /** A cryptographic or integrity check failed outright. */
        HARD_FAIL
    }
}
