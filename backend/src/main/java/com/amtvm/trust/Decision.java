package com.amtvm.trust;

/**
 * The four outcomes the AMTVM model is allowed to produce.
 *
 * <p>{@code INCONCLUSIVE} is not a weak "no". It is a deliberate statement that the
 * system could not obtain enough trustworthy evidence, and that saying "verified"
 * or "fake" would be a guess. The stored value is the enum name; the human wording
 * is in {@link #label()}.</p>
 */
public enum Decision {

    /** Enough independent evidence agrees, and the issuer's own record confirms it. */
    VERIFIED,

    /** A contradiction or a failed cryptographic check was found. */
    SUSPICIOUS,

    /** Too little evidence, or no trustworthy issuer source, to decide either way. */
    INCONCLUSIVE,

    /** The evidence is mixed or incomplete in a way a person must judge. */
    REQUIRES_MANUAL_REVIEW;

    /** Wording used on screen and in the report. */
    public String label() {
        return switch (this) {
            case VERIFIED -> "VERIFIED";
            case SUSPICIOUS -> "SUSPICIOUS";
            case INCONCLUSIVE -> "INCONCLUSIVE";
            case REQUIRES_MANUAL_REVIEW -> "REQUIRES MANUAL REVIEW";
        };
    }
}
