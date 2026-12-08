package com.amtvm.trustregistry;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;

/**
 * Administrator trusted-record endpoints. The security chain requires ROLE_ADMIN
 * for every path under /api/admin/**.
 */
@RestController
@RequestMapping("/api/admin/academic-records")
public class TrustRegistryController {

    private final TrustRegistryService registryService;

    public TrustRegistryController(TrustRegistryService registryService) {
        this.registryService = registryService;
    }

    @GetMapping
    public List<AcademicRecordView> list() {
        return registryService.list();
    }

    @PostMapping
    public AcademicRecordView create(@Valid @RequestBody AcademicRecordRequest request) {
        return registryService.create(request);
    }

    @PutMapping("/{id}")
    public AcademicRecordView update(@PathVariable Long id,
                                     @Valid @RequestBody AcademicRecordRequest request) {
        return registryService.update(id, request);
    }

    @PostMapping("/{id}/retire")
    public AcademicRecordView retire(@PathVariable Long id) {
        return registryService.retire(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        registryService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Optional PDF prefill. Nothing is persisted here. */
    @PostMapping(value = "/prefill", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public RecordPrefillResponse prefill(@RequestParam("file") MultipartFile file) {
        return registryService.prefill(file);
    }
}
