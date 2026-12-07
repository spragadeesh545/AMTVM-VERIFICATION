package com.amtvm.evidence;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Demo signing keys for the mock issuer.
 *
 * <p><strong>SECURITY NOTE.</strong> The private key below is public knowledge. It
 * exists only to sign the synthetic sample certificates in
 * {@code sample-data/certificates}. It is not a real issuer key and must never be
 * used outside this prototype. A real deployment would fetch issuer public keys
 * from an authorised registry and keep private keys inside an HSM.</p>
 *
 * <p>Algorithm: Ed25519 (Java Crypto API).</p>
 */
public final class MockIssuerKeys {

    /** Demo issuer code that owns this key pair. */
    public static final String DEMO_ISSUER = "DIT";

    private static final String PRIVATE_KEY_BASE64 =
            "MC4CAQAwBQYDK2VwBCIEID+FKnGlZQ401GVIagxrhw/OcOeWIA7TZmft//g0jFn6";

    private static final String PUBLIC_KEY_BASE64 =
            "MCowBQYDK2VwAyEATUnqd5Rtkd5jmLA60SFJlOTww818daOXxSBF2rlgGqg=";

    private MockIssuerKeys() {
    }

    /**
     * @return the issuer's public key, or {@code null} when the issuer has no
     *         registered key in this prototype
     */
    public static PublicKey publicKeyFor(String issuerCode) {
        if (issuerCode == null || !DEMO_ISSUER.equalsIgnoreCase(issuerCode.trim())) {
            return null;
        }
        try {
            byte[] encoded = Base64.getDecoder().decode(PUBLIC_KEY_BASE64);
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(encoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Demo public key could not be loaded", ex);
        }
    }

    /** Used only by the sample certificate generator. */
    public static PrivateKey demoPrivateKey() {
        try {
            byte[] encoded = Base64.getDecoder().decode(PRIVATE_KEY_BASE64);
            return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(encoded));
        } catch (Exception ex) {
            throw new IllegalStateException("Demo private key could not be loaded", ex);
        }
    }

    /**
     * Signs the canonical form of a QR payload and returns a Base64 signature.
     */
    public static String sign(String canonicalPayload) {
        try {
            Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(demoPrivateKey());
            signer.update(canonicalPayload.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signer.sign());
        } catch (Exception ex) {
            throw new IllegalStateException("Could not sign demo payload", ex);
        }
    }

    /**
     * @return true only when the signature is valid for this payload and key
     */
    public static boolean verify(String canonicalPayload, String signatureBase64, PublicKey key) {
        if (canonicalPayload == null || signatureBase64 == null || signatureBase64.isBlank() || key == null) {
            return false;
        }
        try {
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(key);
            verifier.update(canonicalPayload.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signatureBase64));
        } catch (Exception ex) {
            return false;
        }
    }

    /**
     * Deterministic canonical string. Field order is fixed so signing and
     * verification always agree, regardless of JSON key order.
     */
    public static String canonical(QrPayload payload) {
        return "certId=" + nz(payload.certificateId())
                + "&issuedAt=" + nz(payload.issuedAt())
                + "&issuerId=" + nz(payload.issuerCode())
                + "&registerNo=" + nz(payload.registerNumber());
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}
