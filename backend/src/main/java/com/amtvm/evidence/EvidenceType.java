package com.amtvm.evidence;

/**
 * The independent evidence sources the AMTVM engine reasons over.
 *
 * <p>Each source answers a different question. No single source is trusted on its
 * own; the engine combines them in Phase 5.</p>
 */
public enum EvidenceType {

    /** Does the certificate text match the institution's trusted academic record? */
    ACADEMIC_RECORD,

    /** Was the document text read reliably (PDF text layer or OCR)? */
    OCR_TEXT,

    /** Does the QR payload agree with the printed fields? */
    QR_CODE,

    /** Is the QR payload signed by the claimed issuer? */
    SIGNATURE,

    /** Is the stored file unchanged since upload (SHA-256 recomputation)? */
    HASH,

    /** Has this exact document been submitted before? */
    DUPLICATE,

    /** Do the certificate fields make sense together? */
    CONSISTENCY
}
