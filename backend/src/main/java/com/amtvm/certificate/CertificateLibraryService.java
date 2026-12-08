package com.amtvm.certificate;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.amtvm.user.User;
import com.amtvm.user.UserRepository;
import com.amtvm.verification.VerificationRequest;
import com.amtvm.verification.VerificationRequestRepository;

/**
 * The shared certificate library.
 *
 * <p>An administrator adds a certificate to the library once. Every verifier can
 * then open that same stored document and run their own verification, without
 * uploading a second copy. The library does not change the trust model: the
 * verification still runs the same evidence modules and trust engine.</p>
 */
@Service
public class CertificateLibraryService {

    private final CertificateRepository certificateRepository;
    private final VerificationRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final CertificateService certificateService;

    public CertificateLibraryService(CertificateRepository certificateRepository,
                                     VerificationRequestRepository requestRepository,
                                     UserRepository userRepository,
                                     CertificateService certificateService) {
        this.certificateRepository = certificateRepository;
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.certificateService = certificateService;
    }

    /** Administrator upload: the document becomes available to every verifier. */
    @Transactional
    public CertificateUploadResponse addToLibrary(org.springframework.web.multipart.MultipartFile file,
                                                  String username) {
        return certificateService.upload(file, username, true);
    }

    /** Administrator view: every library document and how often it was checked. */
    @Transactional(readOnly = true)
    public List<CertificateSummary> listForAdmin() {
        List<CertificateSummary> rows = new ArrayList<>();
        for (Certificate certificate : certificateRepository.findBySharedTrueOrderByUploadedAtDesc()) {
            List<VerificationRequest> requests =
                    requestRepository.findByCertificateIdOrderByCreatedAtDesc(certificate.getId());
            VerificationRequest latest = requests.isEmpty() ? null : requests.get(0);
            rows.add(toSummary(certificate, requests.size(), false, latest));
        }
        return rows;
    }

    /** Verifier view: library documents, with this verifier's own result when present. */
    @Transactional(readOnly = true)
    public List<CertificateSummary> listForVerifier(String username) {
        User user = requireUser(username);
        List<CertificateSummary> rows = new ArrayList<>();
        for (Certificate certificate : certificateRepository.findBySharedTrueOrderByUploadedAtDesc()) {
            List<VerificationRequest> requests =
                    requestRepository.findByCertificateIdOrderByCreatedAtDesc(certificate.getId());
            VerificationRequest mine = requests.stream()
                    .filter(request -> request.getRequestedBy().getId().equals(user.getId()))
                    .findFirst()
                    .orElse(null);
            VerificationRequest latest = requests.isEmpty() ? null : requests.get(0);
            rows.add(toSummary(certificate, requests.size(), mine != null,
                    mine != null ? mine : latest));
        }
        return rows;
    }

    private CertificateSummary toSummary(Certificate certificate,
                                         long verificationCount,
                                         boolean verifiedByMe,
                                         VerificationRequest displayed) {
        User uploader = certificate.getUploadedBy();
        return new CertificateSummary(
                certificate.getId(),
                certificate.getOriginalFilename(),
                certificate.getContentType(),
                certificate.getFileSize(),
                certificate.getUploadedAt(),
                uploader == null ? null : uploader.getUsername(),
                uploader == null ? null : uploader.getFullName(),
                verifiedByMe,
                verificationCount,
                displayed == null ? null : displayed.getDecision(),
                displayed == null ? null : displayed.getId());
    }

    private User requireUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists."));
    }
}
