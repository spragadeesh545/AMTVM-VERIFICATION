package com.amtvm.verification;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Report endpoints.
 *
 * <p>{@code POST} creates the report once; repeating it returns the same reference.
 * {@code GET} downloads the stored PDF.</p>
 */
@RestController
@RequestMapping("/api/verifications")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/{id}/report")
    public ReportView create(@PathVariable Long id,
                             @AuthenticationPrincipal UserDetails principal) {
        return reportService.create(id, principal.getUsername());
    }

    @GetMapping("/{id}/report")
    public ResponseEntity<Resource> download(@PathVariable Long id,
                                             @AuthenticationPrincipal UserDetails principal) {
        Path path = reportService.locate(id, principal.getUsername());
        if (!Files.exists(path)) {
            throw new IllegalArgumentException("The report file is missing from storage.");
        }

        Resource resource = new FileSystemResource(path);
        String filename = path.getFileName().toString();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(filename, StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(resource);
    }
}
