package com.amtvm.verification;

import java.util.Map;

/**
 * One evidence finding as returned to the client.
 *
 * @param weight the share of the available vote this source carried (0 when unavailable)
 */
public record EvidenceView(String type,
                           boolean available,
                           String status,
                           double trustValue,
                           double weight,
                           String explanation,
                           Map<String, Object> details) {
}
