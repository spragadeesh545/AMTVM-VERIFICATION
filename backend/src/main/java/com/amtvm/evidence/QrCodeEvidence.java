package com.amtvm.evidence;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.amtvm.extraction.ExtractedFields;

/**
 * Evidence source 3: does the QR payload agree with the document?
 *
 * <p>The QR code is compared against the trusted record when one exists, otherwise
 * against the printed fields. A QR code that is present but contradicts the
 * document is a strong tampering signal: the document was edited but the code was
 * not regenerated.</p>
 */
@Component
public class QrCodeEvidence implements EvidenceModule {

    @Override
    public EvidenceType type() {
        return EvidenceType.QR_CODE;
    }

    @Override
    public EvidenceResult evaluate(EvidenceContext context) {
        QrPayload qr = context.qrPayload();
        if (qr == null) {
            return EvidenceResult.unavailable(type(),
                    "No usable QR code was found, so the QR cannot confirm or contradict the document.");
        }

        TrustedRecord record = context.trustedRecord();
        ExtractedFields fields = context.fields() == null ? ExtractedFields.empty() : context.fields();

        String expectedRegister = record != null ? record.registerNumber() : fields.registerNumber();
        String expectedCertificateId = record != null ? record.certificateId() : fields.certificateId();

        if (isBlank(expectedRegister) && isBlank(expectedCertificateId)) {
            return EvidenceResult.unavailable(type(),
                    "A QR code was decoded, but there is no record or printed field to compare it against.");
        }

        double registerScore = TextMatch.similarity(qr.registerNumber(), expectedRegister);
        double certificateScore = TextMatch.similarity(qr.certificateId(), expectedCertificateId);
        double score = round((0.5 * registerScore) + (0.5 * certificateScore));

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("qrRegisterNumber", qr.registerNumber());
        details.put("expectedRegisterNumber", expectedRegister);
        details.put("qrCertificateId", qr.certificateId());
        details.put("expectedCertificateId", expectedCertificateId);
        details.put("issuerCode", qr.issuerCode());
        details.put("comparedAgainst", record != null ? "trusted record" : "printed fields");

        EvidenceStatus status;
        String explanation;
        if (score >= 0.95) {
            status = EvidenceStatus.MATCH;
            explanation = "The QR code agrees with the "
                    + (record != null ? "trusted record" : "printed fields") + ".";
        } else if (score >= 0.50) {
            status = EvidenceStatus.PARTIAL_MATCH;
            explanation = "The QR code only partly agrees with the document. "
                    + describeMismatch(qr, expectedRegister, expectedCertificateId);
        } else {
            status = EvidenceStatus.MISMATCH;
            explanation = "The QR code contradicts the document. "
                    + describeMismatch(qr, expectedRegister, expectedCertificateId);
        }

        return EvidenceResult.of(type(), status, score, explanation, details);
    }

    private String describeMismatch(QrPayload qr, String expectedRegister, String expectedCertificateId) {
        StringBuilder text = new StringBuilder();
        if (TextMatch.similarity(qr.registerNumber(), expectedRegister) < 0.95) {
            text.append("QR register number is ").append(orMissing(qr.registerNumber()))
                    .append(" but the document says ").append(orMissing(expectedRegister)).append(". ");
        }
        if (TextMatch.similarity(qr.certificateId(), expectedCertificateId) < 0.95) {
            text.append("QR certificate ID is ").append(orMissing(qr.certificateId()))
                    .append(" but the document says ").append(orMissing(expectedCertificateId)).append(".");
        }
        return text.toString().trim();
    }

    private String orMissing(String value) {
        return isBlank(value) ? "not found" : value;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
