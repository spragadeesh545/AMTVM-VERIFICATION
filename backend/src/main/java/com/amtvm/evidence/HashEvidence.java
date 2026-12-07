package com.amtvm.evidence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Evidence source 5: file integrity at rest.
 *
 * <p>Recomputes the SHA-256 of the stored file and compares it with the fingerprint
 * recorded at upload. This proves the stored document has not been altered since it
 * arrived — it does not, by itself, prove the document is genuine.</p>
 */
@Component
public class HashEvidence implements EvidenceModule {

    @Override
    public EvidenceType type() {
        return EvidenceType.HASH;
    }

    @Override
    public EvidenceResult evaluate(EvidenceContext context) {
        if (context.storedPath() == null || context.sha256Hash() == null) {
            return EvidenceResult.unavailable(type(), "No stored fingerprint is available for this document.");
        }

        Path path = Paths.get(context.storedPath());
        if (!Files.exists(path)) {
            return EvidenceResult.unavailable(type(), "The stored document could not be found on disk.");
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("recordedHash", context.sha256Hash());

        try {
            String actual = Hashing.sha256(path);
            details.put("recomputedHash", actual);

            if (actual.equalsIgnoreCase(context.sha256Hash())) {
                return EvidenceResult.of(type(), EvidenceStatus.VALID, 1.0,
                        "The stored file matches its recorded SHA-256 fingerprint.", details);
            }
            return EvidenceResult.of(type(), EvidenceStatus.INVALID, 0.0,
                    "The stored file no longer matches its recorded fingerprint.", details);

        } catch (IOException ex) {
            return EvidenceResult.error(type(), "The fingerprint could not be recomputed: " + ex.getMessage());
        }
    }
}
