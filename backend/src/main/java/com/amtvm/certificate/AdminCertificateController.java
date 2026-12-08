package com.amtvm.certificate;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Administrator certificate library.
 *
 * <p>An administrator uploads a certificate once. Verifiers then verify the
 * stored document from their own library view. The security chain requires
 * ROLE_ADMIN for every path under /api/admin/**.</p>
 */
@RestController
@RequestMapping("/api/admin/certificates")
public class AdminCertificateController {

    private final CertificateLibraryService libraryService;

    public AdminCertificateController(CertificateLibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    public List<CertificateSummary> list() {
        return libraryService.listForAdmin();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CertificateUploadResponse upload(@RequestParam("file") MultipartFile file,
                                            @AuthenticationPrincipal UserDetails principal) {
        return libraryService.addToLibrary(file, principal.getUsername());
    }
}
