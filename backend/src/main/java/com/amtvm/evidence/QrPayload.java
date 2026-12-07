package com.amtvm.evidence;

/**
 * A decoded QR payload.
 *
 * <p>The prototype format is JSON:</p>
 * <pre>
 * {"certId":"DIT-2025-0001","registerNo":"21CS001",
 *  "issuerId":"DIT","issuedAt":"2025-06-15","sig":"..."}
 * </pre>
 *
 * <p>{@code sig} is optional. When absent, signature evidence is simply
 * unavailable rather than failed.</p>
 */
public record QrPayload(String certificateId,
                        String registerNumber,
                        String issuerCode,
                        String issuedAt,
                        String signature,
                        String raw) {
}
