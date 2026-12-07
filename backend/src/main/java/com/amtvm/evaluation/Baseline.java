package com.amtvm.evaluation;

import java.util.Map;

import com.amtvm.evidence.EvidenceType;
import com.amtvm.trust.TrustWeights;

/**
 * The three simpler methods AMTVM is compared against.
 *
 * <p>Each one is a plausible shortcut a verifier might use, and each one leaves out
 * something the full model keeps:</p>
 *
 * <ul>
 *   <li>{@link #QR_AND_SIGNATURE} trusts the cryptographic proof and ignores the
 *       printed fields. It is fooled when a document is edited but its QR code is
 *       copied unchanged.</li>
 *   <li>{@link #WEIGHTED_AVERAGE} keeps all the sources but has no conflict caps, so
 *       many agreeing checks can outvote one decisive contradiction.</li>
 *   <li>{@link #RECORD_ONLY} trusts the institution's record and ignores the QR and
 *       signature, so it cannot see a forged payload attached to matching fields.</li>
 * </ul>
 */
public enum Baseline {

    QR_AND_SIGNATURE("QR and signature only") {
        @Override
        public Predicted predict(CaseOutcome outcome) {
            EvidenceSnapshot qr = outcome.evidence().get(EvidenceType.QR_CODE.name());
            EvidenceSnapshot signature = outcome.evidence().get(EvidenceType.SIGNATURE.name());

            boolean qrAgrees = qr != null && qr.usable()
                    && ("MATCH".equals(qr.status()) || "VALID".equals(qr.status()));
            boolean signatureValid = signature != null && "VALID".equals(signature.status());
            return qrAgrees && signatureValid ? Predicted.ACCEPT : Predicted.REJECT;
        }
    },

    WEIGHTED_AVERAGE("Plain weighted average") {
        @Override
        public Predicted predict(CaseOutcome outcome) {
            double weightedSum = 0.0;
            double availableWeight = 0.0;

            for (Map.Entry<EvidenceType, Double> entry : TrustWeights.base().entrySet()) {
                EvidenceSnapshot snapshot = outcome.evidence().get(entry.getKey().name());
                if (snapshot != null && snapshot.usable()) {
                    weightedSum += entry.getValue() * snapshot.trustValue();
                    availableWeight += entry.getValue();
                }
            }

            double average = availableWeight == 0.0 ? 0.0 : weightedSum / availableWeight;
            return average >= 0.85 ? Predicted.ACCEPT : Predicted.REJECT;
        }
    },

    RECORD_ONLY("Trusted record only") {
        @Override
        public Predicted predict(CaseOutcome outcome) {
            EvidenceSnapshot record = outcome.evidence().get(EvidenceType.ACADEMIC_RECORD.name());
            return record != null && "MATCH".equals(record.status())
                    ? Predicted.ACCEPT : Predicted.REJECT;
        }
    };

    private final String label;

    Baseline(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public abstract Predicted predict(CaseOutcome outcome);
}
