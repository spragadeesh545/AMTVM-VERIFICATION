package com.amtvm.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SignatureEvidenceTest {

    private final SignatureEvidence module = new SignatureEvidence();

    private QrPayload signedPayload() {
        QrPayload unsigned = new QrPayload("DIT-2025-0001", "21CS001", "DIT", "2025-06-15", null, null);
        String signature = MockIssuerKeys.sign(MockIssuerKeys.canonical(unsigned));
        return new QrPayload("DIT-2025-0001", "21CS001", "DIT", "2025-06-15", signature, null);
    }

    @Test
    @DisplayName("a correctly signed payload is valid")
    void validSignature() {
        EvidenceResult result = module.evaluate(
                TestContexts.withQr(TestContexts.arunFields(), TestContexts.arunRecord(), signedPayload()));

        assertTrue(result.available());
        assertEquals(EvidenceStatus.VALID, result.status());
        assertEquals(1.0, result.trustValue(), 0.0001);
    }

    @Test
    @DisplayName("altering a signed field invalidates the signature")
    void tamperedPayload() {
        QrPayload original = signedPayload();
        QrPayload tampered = new QrPayload(original.certificateId(), "99XX999",
                original.issuerCode(), original.issuedAt(), original.signature(), original.raw());

        EvidenceResult result = module.evaluate(
                TestContexts.withQr(TestContexts.arunFields(), TestContexts.arunRecord(), tampered));

        assertEquals(EvidenceStatus.INVALID, result.status());
        assertEquals(0.0, result.trustValue(), 0.0001);
    }

    @Test
    @DisplayName("an unsigned payload is unavailable, not invalid")
    void unsignedPayload() {
        QrPayload unsigned = new QrPayload("DIT-2025-0001", "21CS001", "DIT", "2025-06-15", null, null);

        EvidenceResult result = module.evaluate(
                TestContexts.withQr(TestContexts.arunFields(), TestContexts.arunRecord(), unsigned));

        assertFalse(result.available());
        assertEquals(EvidenceStatus.UNAVAILABLE, result.status());
    }

    @Test
    @DisplayName("an issuer without a registered key is unavailable")
    void unknownIssuer() {
        QrPayload payload = new QrPayload("SCE-2025-0009", "21CS001", "SCE", "2025-06-15", "abc", null);

        EvidenceResult result = module.evaluate(
                TestContexts.withQr(TestContexts.arunFields(), TestContexts.arunRecord(), payload));

        assertFalse(result.available());
        assertEquals(EvidenceStatus.UNAVAILABLE, result.status());
    }
}
