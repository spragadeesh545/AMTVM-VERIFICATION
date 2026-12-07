package com.amtvm.verification;

import java.util.Map;

/**
 * One evidence finding as returned to the client.
 */
public record EvidenceView(String type,
                           boolean available,
                           String status,
                           double trustValue,
                           String explanation,
                           Map<String, Object> details) {
}
