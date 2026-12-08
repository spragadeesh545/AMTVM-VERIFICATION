package com.amtvm.certificate;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only view of the administrator's certificate library for signed-in users.
 * Verifiers use it to pick a document to verify.
 */
@RestController
@RequestMapping("/api/certificates/library")
public class CertificateLibraryController {

    private final CertificateLibraryService libraryService;

    public CertificateLibraryController(CertificateLibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    public List<CertificateSummary> list(@AuthenticationPrincipal UserDetails principal) {
        return libraryService.listForVerifier(principal.getUsername());
    }
}
