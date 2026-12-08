package com.amtvm.trustregistry;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Active institutions available to the trusted-record form. */
@RestController
@RequestMapping("/api/admin/institutions")
public class InstitutionAdminController {

    private final TrustRegistryService registryService;

    public InstitutionAdminController(TrustRegistryService registryService) {
        this.registryService = registryService;
    }

    @GetMapping
    public List<InstitutionView> list() {
        return registryService.institutions();
    }
}
