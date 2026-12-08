package com.amtvm.trustregistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.amtvm.academicrecord.AcademicRecord;
import com.amtvm.academicrecord.AcademicRecordRepository;
import com.amtvm.certificate.FileStorageService;
import com.amtvm.certificate.StoredFile;
import com.amtvm.extraction.CertificateExtractor;
import com.amtvm.extraction.ExtractedFields;
import com.amtvm.extraction.ExtractionResult;
import com.amtvm.institution.Institution;
import com.amtvm.institution.InstitutionRepository;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

/**
 * Administrator management of the trusted academic records.
 *
 * <p>The prototype treats every record as MOCK data. A PDF upload is only a
 * convenience prefill: the administrator must review and save the values.
 * Retiring a record stops verification from using it. Deleting a record is
 * permanent.</p>
 */
@Service
public class TrustRegistryService {

    private static final Logger log = LoggerFactory.getLogger(TrustRegistryService.class);
    private static final String RETIRED = "RETIRED";

    private final AcademicRecordRepository recordRepository;
    private final InstitutionRepository institutionRepository;
    private final UserRepository userRepository;
    private final FileStorageService storageService;
    private final CertificateExtractor extractor;
    private final PasswordEncoder passwordEncoder;

    public TrustRegistryService(AcademicRecordRepository recordRepository,
                                InstitutionRepository institutionRepository,
                                UserRepository userRepository,
                                FileStorageService storageService,
                                CertificateExtractor extractor,
                                PasswordEncoder passwordEncoder) {
        this.recordRepository = recordRepository;
        this.institutionRepository = institutionRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.extractor = extractor;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<AcademicRecordView> list() {
        return recordRepository.findAllWithInstitution().stream()
                .map(AcademicRecordView::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InstitutionView> institutions() {
        return institutionRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(InstitutionView::from)
                .toList();
    }

    @Transactional
    public AcademicRecordView create(AcademicRecordRequest request) {
        Institution institution = requireInstitution(request.institutionId());
        String registerNumber = required(request.registerNumber(), "Register number is required.");
        String studentName = required(request.studentName(), "Student name is required.");
        String course = required(request.course(), "Course is required.");

        if (recordRepository.existsByInstitutionIdAndRegisterNumber(institution.getId(), registerNumber)) {
            throw new IllegalArgumentException(
                    "A record with register number " + registerNumber + " already exists for "
                            + institution.getCode() + ".");
        }

        AcademicRecord record = new AcademicRecord(
                institution,
                registerNumber,
                studentName,
                course,
                optional(request.department()),
                request.cgpa(),
                request.passingYear(),
                optional(request.certificateId()));
        return AcademicRecordView.from(recordRepository.save(record));
    }

    @Transactional
    public AcademicRecordView update(Long id, AcademicRecordRequest request) {
        AcademicRecord record = requireRecord(id);
        Institution institution = requireInstitution(request.institutionId());
        String registerNumber = required(request.registerNumber(), "Register number is required.");

        if (recordRepository.existsByInstitutionIdAndRegisterNumberAndIdNot(
                institution.getId(), registerNumber, id)) {
            throw new IllegalArgumentException(
                    "A record with register number " + registerNumber + " already exists for "
                            + institution.getCode() + ".");
        }

        record.setInstitution(institution);
        record.setRegisterNumber(registerNumber);
        record.setStudentName(required(request.studentName(), "Student name is required."));
        record.setCourse(required(request.course(), "Course is required."));
        record.setDepartment(optional(request.department()));
        record.setCgpa(request.cgpa());
        record.setPassingYear(request.passingYear());
        record.setCertificateId(optional(request.certificateId()));
        return AcademicRecordView.from(recordRepository.save(record));
    }

    /** Retire: keep the row for audit, but stop using it as trusted data. */
    @Transactional
    public AcademicRecordView retire(Long id) {
        AcademicRecord record = requireRecord(id);
        record.setRecordStatus(RETIRED);
        return AcademicRecordView.from(recordRepository.save(record));
    }

    /**
     * Permanent delete: the record is removed and cannot be restored.
     *
     * <p>Because trusted data is the reference every certificate is judged
     * against, the administrator's password is checked again before the row is
     * removed. A stolen or unattended session alone is therefore not enough to
     * erase the registry.</p>
     */
    @Transactional
    public void delete(Long id, String username, String password) {
        requirePassword(username, password);
        AcademicRecord record = requireRecord(id);
        recordRepository.delete(record);
    }

    /**
     * Extracts a PDF's fields for the form. The temporary upload is deleted
     * immediately: a prefill must not create a certificate or a trusted record.
     */
    public RecordPrefillResponse prefill(MultipartFile file) {
        StoredFile stored = storageService.store(file);
        Path path = Paths.get(stored.path());
        try {
            ExtractionResult extraction = extractor.extract(path, stored.contentType());
            return new RecordPrefillResponse(
                    extraction.fields() == null ? ExtractedFields.empty() : extraction.fields(),
                    extraction.qrPayloads(),
                    extraction.warnings(),
                    extraction.textSource(),
                    extraction.pageCount());
        } finally {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ex) {
                log.warn("Could not delete prefill upload {}: {}", path, ex.getMessage());
            }
        }
    }

    /** Re-check the signed-in administrator's password; never log the value. */
    private void requirePassword(String username, String password) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists."));
        if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Password is incorrect. The record was not deleted.");
        }
    }

    private AcademicRecord requireRecord(Long id) {
        return recordRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Academic record " + id + " was not found."));
    }

    private Institution requireInstitution(Long id) {
        Institution institution = institutionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Institution " + id + " was not found."));
        if (!institution.isActive()) {
            throw new IllegalArgumentException("This institution is not active.");
        }
        return institution;
    }

    private String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
