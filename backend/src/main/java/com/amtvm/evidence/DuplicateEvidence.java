package com.amtvm.evidence;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Evidence source 6: exact duplicate detection.
 *
 * <p>Two uploads of the same bytes have the same SHA-256, so a repeated submission
 * is detectable exactly. A duplicate is treated as a weak negative signal: it may
 * be innocent (re-sending a file) but it is also how a rejected certificate gets
 * resubmitted unchanged.</p>
 */
@Component
public class DuplicateEvidence implements EvidenceModule {

    @Override
    public EvidenceType type() {
        return EvidenceType.DUPLICATE;
    }

    @Override
    public EvidenceResult evaluate(EvidenceContext context) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("priorUploads", context.priorUploadsWithSameHash());
        details.put("sha256Hash", context.sha256Hash());

        if (context.priorUploadsWithSameHash() > 0) {
            return EvidenceResult.of(type(), EvidenceStatus.DUPLICATE_FOUND, 0.2,
                    "This exact file has been uploaded " + context.priorUploadsWithSameHash()
                            + " time(s) before.",
                    details);
        }
        return EvidenceResult.of(type(), EvidenceStatus.MATCH, 1.0,
                "No identical file was found among earlier uploads.", details);
    }
}
