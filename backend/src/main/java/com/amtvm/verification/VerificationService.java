package com.amtvm.verification;

import java.math.BigDecimal;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amtvm.academicrecord.AcademicRecord;
import com.amtvm.academicrecord.AcademicRecordRepository;
import com.amtvm.certificate.Certificate;
import com.amtvm.certificate.CertificateRepository;
import com.amtvm.evidence.EvidenceContext;
import com.amtvm.evidence.EvidenceModule;
import com.amtvm.evidence.EvidenceResult;
import com.amtvm.evidence.QrPayload;
import com.amtvm.evidence.QrPayloadParser;
import com.amtvm.evidence.TrustedRecord;
import com.amtvm.extraction.CertificateExtractor;
import com.amtvm.extraction.ExtractedFields;
import com.amtvm.extraction.ExtractionResult;
import com.amtvm.institution.Institution;
import com.amtvm.institution.InstitutionRepository;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Runs all evidence modules for one uploaded certificate and stores the findings.
 *
 * <p>This service does the orchestration only: load the document, gather reference
 * data, hand a single {@link EvidenceContext} to every module, persist the results.
 * The modules themselves contain the judgement.</p>
 */
@Service
public class VerificationService {

    private static final Logger log = LoggerFactory.getLogger(VerificationService.class);

    private final CertificateRepository certificateRepository;
    private final CertificateExtractor extractor;
    private final UserRepository userRepository;
    private final InstitutionRepository institutionRepository;
    private final AcademicRecordRepository academicRecordRepository;
    private final VerificationRequestRepository requestRepository;
    private final EvidenceRecordRepository evidenceRepository;
    private final List<EvidenceModule> modules;
    private final ObjectMapper objectMapper;

    public VerificationService(CertificateRepository certificateRepository,
                               CertificateExtractor extractor,
                               UserRepository userRepository,
                               InstitutionRepository institutionRepository,
                               AcademicRecordRepository academicRecordRepository,
                               VerificationRequestRepository requestRepository,
                               EvidenceRecordRepository evidenceRepository,
                               List<EvidenceModule> modules,
                               ObjectMapper objectMapper) {
        this.certificateRepository = certificateRepository;
        this.extractor = extractor;
        this.userRepository = userRepository;
        this.institutionRepository = institutionRepository;
        this.academicRecordRepository = academicRecordRepository;
        this.requestRepository = requestRepository;
        this.evidenceRepository = evidenceRepository;
        this.modules = modules;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public VerificationResponse verify(Long certificateId, String username) {
        Certificate certificate = certificateRepository.findById(certificateId)
                .orElseThrow(() -> new IllegalArgumentException("Certificate " + certificateId + " was not found."));

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists."));

        ExtractionResult extraction = extractor.extract(
                Paths.get(certificate.getStoragePath()), certificate.getContentType());

        ExtractedFields fields = extraction.fields() == null ? ExtractedFields.empty() : extraction.fields();
        QrPayload qr = firstParsedQr(extraction.qrPayloads());

        String registerNumber = notBlank(fields.registerNumber())
                ? fields.registerNumber()
                : (qr == null ? null : qr.registerNumber());

        Institution institution = resolveInstitution(qr);
        AcademicRecord record = resolveRecord(institution, registerNumber);
        if (record != null && institution == null) {
            institution = record.getInstitution();
        }

        TrustedRecord trusted = toTrustedRecord(record);
        int priorUploads = (int) Math.max(0, certificateRepository.countBySha256Hash(certificate.getSha256Hash()) - 1);

        EvidenceContext context = new EvidenceContext(
                fields,
                extraction.textSource(),
                extraction.text(),
                qr,
                certificate.getSha256Hash(),
                certificate.getStoragePath(),
                trusted,
                institution == null ? null : institution.getCode(),
                institution == null ? null : institution.getName(),
                institution == null ? null : institution.getVerificationChannel().name(),
                priorUploads > 0,
                priorUploads);

        List<EvidenceResult> results = runModules(context);

        VerificationRequest request = requestRepository.save(
                new VerificationRequest(certificate, user, institution, registerNumber));
        request.setStatus("EVIDENCE_COLLECTED");
        requestRepository.save(request);

        for (EvidenceResult result : results) {
            evidenceRepository.save(new EvidenceRecord(
                    request.getId(),
                    result.type().name(),
                    result.available(),
                    result.status().name(),
                    BigDecimal.valueOf(result.trustValue()),
                    null,
                    result.explanation(),
                    toJson(result.details())));
        }

        return toResponse(request, results);
    }

    @Transactional(readOnly = true)
    public VerificationResponse get(Long requestId, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists."));

        VerificationRequest request = requestRepository
                .findByIdAndRequestedById(requestId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Verification " + requestId + " was not found."));

        List<EvidenceView> evidence = new ArrayList<>();
        for (EvidenceRecord row : evidenceRepository.findByVerificationRequestIdOrderByIdAsc(requestId)) {
            evidence.add(new EvidenceView(
                    row.getEvidenceType(),
                    row.isAvailable(),
                    row.getStatus(),
                    row.getTrustValue() == null ? 0.0 : row.getTrustValue().doubleValue(),
                    row.getExplanation(),
                    fromJson(row.getDetails())));
        }

        Institution institution = request.getInstitution();
        return new VerificationResponse(
                request.getId(),
                request.getCertificate().getId(),
                request.getRegisterNumber(),
                institution == null ? null : institution.getCode(),
                institution == null ? null : institution.getName(),
                institution == null ? null : institution.getVerificationChannel().name(),
                request.getStatus(),
                request.getDecision(),
                request.getTrustScore() == null ? null : request.getTrustScore().doubleValue(),
                request.getConfidence() == null ? null : request.getConfidence().doubleValue(),
                request.getCreatedAt(),
                evidence);
    }

    private List<EvidenceResult> runModules(EvidenceContext context) {
        List<EvidenceResult> results = new ArrayList<>();
        for (EvidenceModule module : modules) {
            try {
                results.add(module.evaluate(context));
            } catch (RuntimeException ex) {
                log.warn("Evidence module {} failed: {}", module.type(), ex.getMessage());
                results.add(EvidenceResult.error(module.type(),
                        "This check could not be completed: " + ex.getMessage()));
            }
        }
        results.sort(Comparator.comparingInt(result -> result.type().ordinal()));
        return results;
    }

    private Institution resolveInstitution(QrPayload qr) {
        if (qr == null || qr.issuerCode() == null || qr.issuerCode().isBlank()) {
            return null;
        }
        return institutionRepository.findByCode(qr.issuerCode().trim()).orElse(null);
    }

    private AcademicRecord resolveRecord(Institution institution, String registerNumber) {
        if (registerNumber == null || registerNumber.isBlank()) {
            return null;
        }
        if (institution != null) {
            AcademicRecord byInstitution = academicRecordRepository
                    .findByInstitutionIdAndRegisterNumber(institution.getId(), registerNumber)
                    .orElse(null);
            if (byInstitution != null) {
                return byInstitution;
            }
        }
        List<AcademicRecord> candidates = academicRecordRepository.findByRegisterNumber(registerNumber);
        return candidates.size() == 1 ? candidates.get(0) : null;
    }

    private TrustedRecord toTrustedRecord(AcademicRecord record) {
        if (record == null) {
            return null;
        }
        Institution institution = record.getInstitution();
        return new TrustedRecord(
                record.getRegisterNumber(),
                record.getStudentName(),
                record.getCourse(),
                record.getDepartment(),
                record.getCgpa() == null ? null : record.getCgpa().toPlainString(),
                record.getPassingYear(),
                record.getCertificateId(),
                institution == null ? null : institution.getCode(),
                institution == null ? null : institution.getName(),
                institution == null ? null : institution.getVerificationChannel().name());
    }

    private QrPayload firstParsedQr(List<String> payloads) {
        if (payloads == null) {
            return null;
        }
        for (String raw : payloads) {
            QrPayload payload = QrPayloadParser.parse(raw);
            if (payload != null) {
                return payload;
            }
        }
        return null;
    }

    private VerificationResponse toResponse(VerificationRequest request, List<EvidenceResult> results) {
        List<EvidenceView> evidence = results.stream()
                .map(result -> new EvidenceView(
                        result.type().name(),
                        result.available(),
                        result.status().name(),
                        round(result.trustValue()),
                        result.explanation(),
                        result.details()))
                .toList();

        Institution institution = request.getInstitution();
        return new VerificationResponse(
                request.getId(),
                request.getCertificate().getId(),
                request.getRegisterNumber(),
                institution == null ? null : institution.getCode(),
                institution == null ? null : institution.getName(),
                institution == null ? null : institution.getVerificationChannel().name(),
                request.getStatus(),
                request.getDecision(),
                request.getTrustScore() == null ? null : request.getTrustScore().doubleValue(),
                request.getConfidence() == null ? null : request.getConfidence().doubleValue(),
                request.getCreatedAt(),
                evidence);
    }

    private String toJson(Map<String, Object> details) {
        try {
            return objectMapper.writeValueAsString(details == null ? Map.of() : details);
        } catch (Exception ex) {
            log.warn("Could not serialise evidence details: {}", ex.getMessage());
            return "{}";
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, LinkedHashMap.class);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
