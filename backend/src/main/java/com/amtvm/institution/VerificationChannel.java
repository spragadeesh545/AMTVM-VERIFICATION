package com.amtvm.institution;

/**
 * How a trusted academic record can be verified for an institution.
 *
 * <p>This is central to honest reporting: if no reliable channel exists,
 * the AMTVM engine must return INCONCLUSIVE rather than guessing.</p>
 */
public enum VerificationChannel {
    /** An authorised institutional API exists (future work). */
    API,
    /** An authorised staff portal or manual verification request is required. */
    MANUAL,
    /** No reliable verification channel is available. */
    NONE
}
