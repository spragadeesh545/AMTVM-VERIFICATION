package com.amtvm.evidence;

import java.security.PublicKey;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Evidence source 4: issuer digital signature over the QR payload.
 *
 * <p>Uses Ed25519 through the Java Crypto API. The signature covers the canonical
 * form of the payload, so changing any field invalidates it.</p>
 *
 * <p>When the payload is unsigned, or the issuer has no registered public key, the
 * result is <em>unavailable</em>, never <em>invalid</em>. An unsigned certificate is
 * not proof of forgery.</p>
 */
@Component
public class SignatureEvidence implements EvidenceModule {

    @Override
    public EvidenceType type() {
        return EvidenceType.SIGNATURE;
    }

    @Override
    public EvidenceResult evaluate(EvidenceContext context) {
        QrPayload qr = context.qrPayload();
        if (qr == null) {
            return EvidenceResult.unavailable(type(),
                    "No QR code was found, so there is no issuer signature to verify.");
        }
        if (qr.signature() == null || qr.signature().isBlank()) {
            return EvidenceResult.unavailable(type(),
                    "The QR payload is not signed by the issuer, so its origin cannot be proven.");
        }

        PublicKey key = MockIssuerKeys.publicKeyFor(qr.issuerCode());
        if (key == null) {
            return EvidenceResult.unavailable(type(),
                    "No public key is registered for issuer " + (qr.issuerCode() == null ? "(unknown)" : qr.issuerCode())
                            + ", so the signature cannot be checked.");
        }

        boolean valid = MockIssuerKeys.verify(MockIssuerKeys.canonical(qr), qr.signature(), key);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("algorithm", "Ed25519");
        details.put("issuerCode", qr.issuerCode());
        details.put("signedFields", "certId, issuedAt, issuerId, registerNo");

        if (valid) {
            return EvidenceResult.of(type(), EvidenceStatus.VALID, 1.0,
                    "The QR payload carries a valid signature from issuer " + qr.issuerCode() + ".", details);
        }
        return EvidenceResult.of(type(), EvidenceStatus.INVALID, 0.0,
                "The QR payload signature does not verify. The payload may have been altered.", details);
    }
}
