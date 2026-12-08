package com.amtvm.certificate;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.amtvm.extraction.CertificateExtractor;
import com.amtvm.extraction.ExtractionResult;
import com.amtvm.user.User;
import com.amtvm.user.UserRepository;

/**
 * Upload workflow: validate -> store -> fingerprint -> extract -> persist.
 *
 * <p>Duplicate detection here is informational. Phase 4 turns the fingerprint
 * into a proper evidence source with its own trust value.</p>
 */
@Service
public class CertificateService {

    private static final int PREVIEW_LIMIT = 2000;

    private final FileStorageService storageService;
    private final CertificateExtractor extractor;
    private final CertificateRepository certificateRepository;
    private final UserRepository userRepository;

    public CertificateService(FileStorageService storageService,
                              CertificateExtractor extractor,
                              CertificateRepository certificateRepository,
                              UserRepository userRepository) {
        this.storageService = storageService;
        this.extractor = extractor;
        this.certificateRepository = certificateRepository;
        this.userRepository = userRepository;
    }

    /** A verifier's private upload: only the uploader may verify it. */
    @Transactional
    public CertificateUploadResponse upload(MultipartFile file, String username) {
        return upload(file, username, false);
    }

    /**
     * Stores a certificate. {@code shared} marks an administrator library upload,
     * which every verifier may verify.
     */
    @Transactional
    public CertificateUploadResponse upload(MultipartFile file, String username, boolean shared) {
        StoredFile stored = storageService.store(file);
        boolean duplicate = certificateRepository.existsBySha256Hash(stored.sha256Hash());

        Path path = Paths.get(stored.path());
        ExtractionResult extraction = extractor.extract(path, stored.contentType());

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));

        Certificate certificate = new Certificate(
                user,
                stored.originalFilename(),
                stored.storedFilename(),
                stored.contentType(),
                stored.size(),
                stored.sha256Hash(),
                stored.path());
        certificate.setShared(shared);
        certificate.setLibraryDocument(shared);
        certificateRepository.save(certificate);

        List<String> warnings = new ArrayList<>(extraction.warnings());
        if (duplicate) {
            warnings.add("This exact document fingerprint was uploaded before.");
        }

        ExtractionView view = new ExtractionView(
                extraction.textSource(),
                extraction.pageCount(),
                extraction.qrPayloads(),
                extraction.fields(),
                List.copyOf(warnings),
                preview(extraction.text()));

        return new CertificateUploadResponse(
                certificate.getId(),
                certificate.getOriginalFilename(),
                certificate.getContentType(),
                certificate.getFileSize(),
                certificate.getSha256Hash(),
                duplicate,
                certificate.getUploadedAt(),
                view);
    }

    private String preview(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() <= PREVIEW_LIMIT ? trimmed : trimmed.substring(0, PREVIEW_LIMIT) + "…";
    }
}
