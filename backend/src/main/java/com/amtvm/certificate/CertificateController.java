package com.amtvm.certificate;

import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Certificate upload endpoint.
 *
 * <p>Requires authentication (any role). The file is validated by content, not
 * by the client-supplied type, and stored under a generated name.</p>
 */
@RestController
@RequestMapping("/api/certificates")
public class CertificateController {

    private final CertificateService certificateService;

    public CertificateController(CertificateService certificateService) {
        this.certificateService = certificateService;
    }

    @PreAuthorize("hasRole('VERIFIER')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CertificateUploadResponse upload(@RequestParam("file") MultipartFile file,
                                            @AuthenticationPrincipal UserDetails principal) {
        return certificateService.upload(file, principal.getUsername());
    }
}
