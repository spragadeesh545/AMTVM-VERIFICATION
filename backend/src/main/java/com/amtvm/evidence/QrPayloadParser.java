package com.amtvm.evidence;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Turns a raw QR string into a {@link QrPayload}.
 *
 * <p>Returns {@code null} when the payload is not the expected JSON object. A QR
 * code that merely contains a URL or random text is not an error; it is simply not
 * usable as structured evidence.</p>
 */
public final class QrPayloadParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private QrPayloadParser() {
    }

    public static QrPayload parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(raw);
            if (node == null || !node.isObject()) {
                return null;
            }
            String certificateId = text(node, "certId");
            String registerNumber = text(node, "registerNo");
            String issuerCode = text(node, "issuerId");
            String issuedAt = text(node, "issuedAt");
            String signature = text(node, "sig");

            if (certificateId == null && registerNumber == null && issuerCode == null) {
                return null;
            }
            return new QrPayload(certificateId, registerNumber, issuerCode, issuedAt, signature, raw);
        } catch (Exception ex) {
            return null;
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text.trim();
    }
}
