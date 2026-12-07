package com.amtvm.trust;

import java.util.EnumMap;
import java.util.Map;

import com.amtvm.evidence.EvidenceType;

/**
 * The base vote of every evidence source.
 *
 * <p>The numbers sum to 1.00 and encode one principle: evidence that comes from the
 * issuer outranks evidence the system generates itself.</p>
 *
 * <ul>
 *   <li>{@code ACADEMIC_RECORD} 0.30 — the institution's own data, the strongest signal.</li>
 *   <li>{@code SIGNATURE} 0.15 — cryptographic proof of the payload's origin.</li>
 *   <li>{@code CONSISTENCY} 0.13 — internal plausibility, never proof on its own.</li>
 *   <li>{@code QR_CODE} 0.12 — binds document to payload, but a QR can be copied.</li>
 *   <li>{@code HASH} 0.10 — integrity at rest only.</li>
 *   <li>{@code OCR_TEXT} 0.10 — a tool measurement, not authenticity.</li>
 *   <li>{@code DUPLICATE} 0.10 — a fraud signal, but re-uploading is a common mistake.</li>
 * </ul>
 */
public final class TrustWeights {

    private TrustWeights() {
    }

    public static Map<EvidenceType, Double> base() {
        Map<EvidenceType, Double> weights = new EnumMap<>(EvidenceType.class);
        weights.put(EvidenceType.ACADEMIC_RECORD, 0.30);
        weights.put(EvidenceType.SIGNATURE, 0.15);
        weights.put(EvidenceType.CONSISTENCY, 0.13);
        weights.put(EvidenceType.QR_CODE, 0.12);
        weights.put(EvidenceType.HASH, 0.10);
        weights.put(EvidenceType.OCR_TEXT, 0.10);
        weights.put(EvidenceType.DUPLICATE, 0.10);
        return weights;
    }
}
