package com.amtvm.evidence;

/**
 * Outcome of a single evidence check.
 *
 * <p>{@link #UNAVAILABLE} is deliberately distinct from {@link #INVALID}: a missing
 * QR code or an unknown issuer is not evidence of fraud. It only reduces how much
 * the system can confirm.</p>
 */
public enum EvidenceStatus {

    /** The evidence agrees with the reference data. */
    MATCH,

    /** The evidence partly agrees. */
    PARTIAL_MATCH,

    /** The evidence contradicts the reference data. */
    MISMATCH,

    /** The evidence itself is well formed and passes its check. */
    VALID,

    /** The evidence itself fails its check (bad signature, altered file). */
    INVALID,

    /** The same document has been submitted before. A warning, not proof of fraud. */
    DUPLICATE_FOUND,

    /** The source could not be used at all. Not a fraud signal. */
    UNAVAILABLE,

    /** The check crashed. Also not a fraud signal. */
    ERROR
}
