package com.amtvm.evaluation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.amtvm.certificate.CertificateService;
import com.amtvm.certificate.CertificateUploadResponse;
import com.amtvm.tools.EvaluationDatasetGenerator;
import com.amtvm.verification.EvidenceView;
import com.amtvm.verification.VerificationResponse;
import com.amtvm.verification.VerificationService;

/**
 * Runs the labelled dataset through the live pipeline and writes the results.
 *
 * <p>This is an offline developer tool, not part of the web request flow. It is only
 * created when {@code app.evaluation.enabled=true}. It clears verification history
 * before and after the run so the duplicate check sees a known starting point and the
 * demo database is left clean.</p>
 */
@Service
public class EvaluationService {

    private static final Logger log = LoggerFactory.getLogger(EvaluationService.class);

    private final CertificateService certificateService;
    private final VerificationService verificationService;
    private final JdbcTemplate jdbcTemplate;
    private final EvaluationCalculator calculator = new EvaluationCalculator();
    private final Path datasetDirectory;
    private final Path docsDirectory;

    public EvaluationService(CertificateService certificateService,
                             VerificationService verificationService,
                             JdbcTemplate jdbcTemplate,
                             @Value("${app.evaluation.dataset-dir:../sample-data/evaluation}")
                             String datasetDirectory,
                             @Value("${app.evaluation.docs-dir:../docs}") String docsDirectory) {
        this.certificateService = certificateService;
        this.verificationService = verificationService;
        this.jdbcTemplate = jdbcTemplate;
        this.datasetDirectory = Paths.get(datasetDirectory).toAbsolutePath().normalize();
        this.docsDirectory = Paths.get(docsDirectory).toAbsolutePath().normalize();
    }

    public EvaluationReport run() throws IOException {
        Files.createDirectories(datasetDirectory);
        Files.createDirectories(docsDirectory);

        reset("before the run");

        List<EvaluationCase> cases = EvaluationDatasetGenerator.generateIfMissing(datasetDirectory);
        List<CaseOutcome> outcomes = new ArrayList<>();

        for (EvaluationCase testCase : cases) {
            Path file = datasetDirectory.resolve(testCase.filename());
            CertificateUploadResponse upload = certificateService.upload(
                    new FileMultipartFile(file), "verifier");
            VerificationResponse result = verificationService.verify(upload.id(), "verifier");

            CaseOutcome outcome = toOutcome(testCase, result);
            outcomes.add(outcome);

            log.info("[{}] {} -> {} (score {})", testCase.id(), testCase.filename(),
                    result.decision(), String.format("%.2f", outcome.score()));
        }

        EvaluationReport report = calculator.calculate(outcomes, LocalDateTime.now());
        Files.writeString(docsDirectory.resolve("evaluation-results.md"),
                EvaluationMarkdown.render(report), StandardCharsets.UTF_8);
        Files.writeString(docsDirectory.resolve("evaluation-cases.csv"),
                EvaluationCsv.render(report), StandardCharsets.UTF_8);

        reset("after the run");
        return report;
    }

    /**
     * Verifies one file through the real pipeline and prints the result.
     *
     * <p>This is the offline equivalent of uploading a single document in the web
     * application. It is separate from the labelled dataset so a personal demo file
     * never changes the published evaluation numbers. History is reset before and
     * after the check, so the duplicate detector starts from a clean state.</p>
     */
    public VerificationResponse runSingleFile(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("File not found: " + file);
        }

        reset("before the single-file check");

        CertificateUploadResponse upload = certificateService.upload(
                new FileMultipartFile(file), "verifier");
        VerificationResponse result = verificationService.verify(upload.id(), "verifier");

        log.info("Single-file check: {}", file.getFileName());
        log.info("Decision: {}  score={}  confidence={}  coverage={}",
                result.decision(), number(result.trustScore()),
                number(result.confidence()), number(result.coverage()));
        log.info("Reason: {}", result.reason());
        for (EvidenceView view : result.evidence()) {
            log.info("  {} {} trust={}", view.type(), view.status(), number(view.trustValue()));
        }

        reset("after the single-file check");
        return result;
    }

    private CaseOutcome toOutcome(EvaluationCase testCase, VerificationResponse result) {
        Map<String, EvidenceSnapshot> evidence = new LinkedHashMap<>();
        for (EvidenceView view : result.evidence()) {
            evidence.put(view.type(), new EvidenceSnapshot(
                    view.available(), view.status(), view.trustValue()));
        }

        return new CaseOutcome(
                testCase,
                result.decision(),
                value(result.trustScore()),
                value(result.confidence()),
                value(result.coverage()),
                result.reason(),
                result.conflicts() == null ? 0 : result.conflicts().size(),
                evidence);
    }

    private void reset(String when) {
        List<String> storedPaths = jdbcTemplate.queryForList(
                "SELECT storage_path FROM certificates", String.class);

        jdbcTemplate.update("DELETE FROM verification_reports");
        jdbcTemplate.update("DELETE FROM trust_vectors");
        jdbcTemplate.update("DELETE FROM evidence_results");
        jdbcTemplate.update("DELETE FROM verification_requests");
        jdbcTemplate.update("DELETE FROM certificates");

        int deletedFiles = 0;
        for (String storedPath : storedPaths) {
            try {
                if (storedPath != null && Files.deleteIfExists(Paths.get(storedPath))) {
                    deletedFiles++;
                }
            } catch (IOException ex) {
                log.warn("Could not delete evaluation upload {}: {}", storedPath, ex.getMessage());
            }
        }

        log.warn("Cleared verification history {} ({} certificate file(s)).", when, deletedFiles);
    }

    private double value(Double value) {
        return value == null ? 0.0 : value;
    }

    private String number(Double value) {
        return String.format("%.2f", value(value));
    }
}
