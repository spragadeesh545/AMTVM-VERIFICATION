package com.amtvm.verification;

import java.math.BigDecimal;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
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
import com.amtvm.trust.Conflict;
import com.amtvm.trust.TrustEngine;
import com.amtvm.trust.TrustVector;
import com.amtvm.trust.TrustWeights;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Runs all evidence modules for one uploaded certificate, asks the trust engine for a
 * decision, and stores both the findings and the reasoning.
 *
 * <p>This service does the orchestration only: load the document, gather reference
 * data, hand a single {@link EvidenceContext} to every module, pass the results to the
 * engine, persist everything. The judgement lives in the evidence modules and the
 * {@link TrustEngine}, both of which are pure and unit tested.</p>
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
    private final TrustVectorRecordRepository trustVectorRepository;
    private final TrustEngine trustEngine;
    private final List<EvidenceModule> modules;
    private final ObjectMapper objectMapper;

    public VerificationService(CertificateRepository certificateRepository,
                               CertificateExtractor extractor,
                               UserRepository userRepository,
                               InstitutionRepository institutionRepository,
                               AcademicRecordRepository academicRecordRepository,
                               VerificationRequestRepository requestRepository,
                               EvidenceRecordRepository evidenceRepository,
                               TrustVectorRecordRepository trustVectorRepository,
                               TrustEngine trustEngine,
                               List<EvidenceModule> modules,
                               ObjectMapper objectMapper) {
        this.certificateRepository = certificateRepository;
        this.extractor = extractor;
        this.userRepository = userRepository;
        this.institutionRepository = institutionRepository;
        this.academicRecordRepository = academicRecordRepository;
        this.requestRepository = requestRepository;
        this.evidenceRepository = evidenceRepository;
        this.trustVectorRepository = trustVectorRepository;
        this.trustEngine = trustEngine;
        this.modules = modules;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public VerificationResponse verify(Long certificateId, String username) {
        User user = requireUser(username);

        // Separation of duties: administrators add documents to the library,
        // verifiers run the checks. A verifier may check their own upload or a
        // document the administrator shared.
        if (!isVerifier(user)) {
            throw new AccessDeniedException("Only verifier accounts can run a verification.");
        }

        Certificate certificate = certificateRepository.findById(certificateId)
                .orElseThrow(() -> new IllegalArgumentException("Certificate " + certificateId + " was not found."));

        if (!certificate.isShared() && !isUploader(certificate, user)) {
            throw new AccessDeniedException(
                    "This certificate belongs to another user. Use the shared certificate library.");
        }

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
        TrustVector vector = trustEngine.evaluate(results, context);

        VerificationRequest request = requestRepository.save(
                new VerificationRequest(certificate, user, institution, registerNumber));
        request.setStatus("COMPLETED");
        request.setDecision(vector.decision().name());
        request.setTrustScore(BigDecimal.valueOf(vector.score()));
        request.setConfidence(BigDecimal.valueOf(vector.confidence()));
        request.setCompletedAt(LocalDateTime.now());
        requestRepository.save(request);

        for (EvidenceResult result : results) {
            double share = vector.weightShare().getOrDefault(result.type(), 0.0);
            evidenceRepository.save(new EvidenceRecord(
                    request.getId(),
                    result.type().name(),
                    result.available(),
                    result.status().name(),
                    BigDecimal.valueOf(result.trustValue()),
                    BigDecimal.valueOf(round(share)),
                    result.explanation(),
                    toJson(result.details())));
        }

        trustVectorRepository.save(new TrustVectorRecord(
                request.getId(),
                toJson(vectorPayload(vector)),
                toJson(conflictPayload(vector)),
                toJson(TrustWeights.base()),
                BigDecimal.valueOf(vector.score()),
                BigDecimal.valueOf(vector.confidence()),
                vector.decision().name(),
                TrustEngine.MODEL_VERSION));

        return toResponse(request, results, vector);
    }

    @Transactional(readOnly = true)
    public VerificationResponse get(Long requestId, String username) {
        User user = requireUser(username);

        // Verifiers may only open their own runs; administrators may open any run,
        // matching what the history list already shows them.
        VerificationRequest request = findAuthorized(requestId, user);

        TrustVectorRecord stored = trustVectorRepository.findByVerificationRequestId(requestId).orElse(null);
        Map<String, Object> vectorJson = stored == null ? Map.of() : fromJson(stored.getVectorJson());
        Map<String, Object> weightShare = asMap(vectorJson.get("weightShare"));

        List<EvidenceView> evidence = new ArrayList<>();
        for (EvidenceRecord row : evidenceRepository.findByVerificationRequestIdOrderByIdAsc(requestId)) {
            evidence.add(new EvidenceView(
                    row.getEvidenceType(),
                    row.isAvailable(),
                    row.getStatus(),
                    row.getTrustValue() == null ? 0.0 : row.getTrustValue().doubleValue(),
                    row.getWeight() == null ? 0.0 : row.getWeight().doubleValue(),
                    row.getExplanation(),
                    fromJson(row.getDetails())));
        }

        List<ConflictView> conflicts = stored == null
                ? List.of()
                : conflictsFrom(stored.getConflictsJson());

        Institution institution = request.getInstitution();
        return new VerificationResponse(
                request.getId(),
                request.getCertificate().getId(),
                request.getCertificate().getOriginalFilename(),
                request.getRegisterNumber(),
                institution == null ? null : institution.getCode(),
                institution == null ? null : institution.getName(),
                institution == null ? null : institution.getVerificationChannel().name(),
                request.getStatus(),
                request.getDecision(),
                request.getTrustScore() == null ? null : request.getTrustScore().doubleValue(),
                request.getConfidence() == null ? null : request.getConfidence().doubleValue(),
                asDouble(vectorJson.get("coverage")),
                asString(vectorJson.get("reason")),
                stored == null ? TrustEngine.MODEL_VERSION : stored.getModelVersion(),
                conflicts,
                request.getCreatedAt(),
                evidence,
                request.getReviewNote(),
                request.getReviewedBy() == null ? null : request.getReviewedBy().getUsername(),
                request.getReviewedAt());
    }

    /**
     * Records a manual review note. A verifier may review their own run; an
     * administrator may review any run.
     */
    @Transactional
    public VerificationResponse review(Long requestId, String username, String note) {
        User user = requireUser(username);
        VerificationRequest request = findAuthorized(requestId, user);
        request.applyReview(user, note == null ? null : note.trim(), LocalDateTime.now());
        requestRepository.save(request);
        return get(requestId, username);
    }

    /** Counts the same rows the history page shows. */
    @Transactional(readOnly = true)
    public DecisionSummary summary(String username) {
        return DecisionSummary.of(list(username));
    }

    /** CSV of the same rows the history page shows. */
    @Transactional(readOnly = true)
    public String exportCsv(String username) {
        return VerificationCsv.render(list(username));
    }

    /** History: verifiers see their own runs, administrators see every run. */
    @Transactional(readOnly = true)
    public List<VerificationSummary> list(String username) {
        User user = requireUser(username);

        List<VerificationRequest> requests = isAdmin(user)
                ? requestRepository.findAllByOrderByCreatedAtDesc()
                : requestRepository.findByRequestedByIdOrderByCreatedAtDesc(user.getId());

        return requests.stream().map(this::toSummary).toList();
    }

    private VerificationSummary toSummary(VerificationRequest request) {
        Institution institution = request.getInstitution();
        return new VerificationSummary(
                request.getId(),
                request.getCertificate().getId(),
                request.getCertificate().getOriginalFilename(),
                request.getRegisterNumber(),
                institution == null ? null : institution.getCode(),
                request.getDecision(),
                request.getTrustScore() == null ? null : request.getTrustScore().doubleValue(),
                request.getConfidence() == null ? null : request.getConfidence().doubleValue(),
                request.getCreatedAt(),
                request.getReviewedAt() != null,
                request.getReviewNote());
    }

    private VerificationRequest findAuthorized(Long requestId, User user) {
        return (isAdmin(user)
                ? requestRepository.findById(requestId)
                : requestRepository.findByIdAndRequestedById(requestId, user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Verification " + requestId + " was not found."));
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists."));
    }

    private boolean isAdmin(User user) {
        return user.getRoles().stream().anyMatch(role -> "ROLE_ADMIN".equals(role.getName()));
    }

    private boolean isVerifier(User user) {
        return user.getRoles().stream().anyMatch(role -> "ROLE_VERIFIER".equals(role.getName()));
    }

    private boolean isUploader(Certificate certificate, User user) {
        return certificate.getUploadedBy() != null
                && certificate.getUploadedBy().getId().equals(user.getId());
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
                    .findByInstitutionIdAndRegisterNumberAndRecordStatus(
                            institution.getId(), registerNumber, AcademicRecordRepository.ACTIVE)
                    .orElse(null);
            if (byInstitution != null) {
                return byInstitution;
            }
        }
        List<AcademicRecord> candidates = academicRecordRepository
                .findByRegisterNumberAndRecordStatus(registerNumber, AcademicRecordRepository.ACTIVE);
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

    private VerificationResponse toResponse(VerificationRequest request, List<EvidenceResult> results,
                                            TrustVector vector) {
        List<EvidenceView> evidence = results.stream()
                .map(result -> new EvidenceView(
                        result.type().name(),
                        result.available(),
                        result.status().name(),
                        round(result.trustValue()),
                        round(vector.weightShare().getOrDefault(result.type(), 0.0)),
                        result.explanation(),
                        result.details()))
                .toList();

        List<ConflictView> conflicts = vector.conflicts().stream()
                .map(conflict -> new ConflictView(
                        conflict.field(),
                        conflict.severity().name(),
                        conflict.message()))
                .toList();

        Institution institution = request.getInstitution();
        return new VerificationResponse(
                request.getId(),
                request.getCertificate().getId(),
                request.getCertificate().getOriginalFilename(),
                request.getRegisterNumber(),
                institution == null ? null : institution.getCode(),
                institution == null ? null : institution.getName(),
                institution == null ? null : institution.getVerificationChannel().name(),
                request.getStatus(),
                vector.decision().name(),
                vector.score(),
                vector.confidence(),
                vector.coverage(),
                vector.reason(),
                TrustEngine.MODEL_VERSION,
                conflicts,
                request.getCreatedAt(),
                evidence,
                request.getReviewNote(),
                request.getReviewedBy() == null ? null : request.getReviewedBy().getUsername(),
                request.getReviewedAt());
    }

    private Map<String, Object> vectorPayload(TrustVector vector) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("score", vector.score());
        payload.put("confidence", vector.confidence());
        payload.put("coverage", vector.coverage());
        payload.put("reason", vector.reason());
        payload.put("recordConfirmed", vector.recordConfirmed());
        payload.put("trustValues", vector.trustValues());
        payload.put("weightShare", vector.weightShare());
        return payload;
    }

    private List<Map<String, Object>> conflictPayload(TrustVector vector) {
        List<Map<String, Object>> payload = new ArrayList<>();
        for (Conflict conflict : vector.conflicts()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("field", conflict.field());
            entry.put("severity", conflict.severity().name());
            entry.put("message", conflict.message());
            payload.add(entry);
        }
        return payload;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (Exception ex) {
            log.warn("Could not serialise engine output: {}", ex.getMessage());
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

    @SuppressWarnings("unchecked")
    private List<ConflictView> conflictsFrom(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<Map<String, Object>> rows = objectMapper.readValue(json, List.class);
            List<ConflictView> conflicts = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                conflicts.add(new ConflictView(
                        asString(row.get("field")),
                        asString(row.get("severity")),
                        asString(row.get("message"))));
            }
            return conflicts;
        } catch (Exception ex) {
            return List.of();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private Double asDouble(Object value) {
        return value instanceof Number number ? number.doubleValue() : null;
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private double round(double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
