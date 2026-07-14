package com.recordiq.controller;

import com.recordiq.dto.ApplyLicenseRequest;
import com.recordiq.dto.LicenseResponse;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.LicenseService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/license")
public class LicenseController {

    private final LicenseService licenseService;

    public LicenseController(LicenseService licenseService) {
        this.licenseService = licenseService;
    }

    @GetMapping
    public LicenseResponse getCurrent(@AuthenticationPrincipal UserPrincipal principal) {
        return licenseService.getCurrentLicense(principal.getOrganizationId());
    }

    /** Accepts the two Base64 blobs produced by tools/license-issuer/IssueLicense.java. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public LicenseResponse apply(@AuthenticationPrincipal UserPrincipal principal,
                                  @Valid @RequestBody ApplyLicenseRequest request) {
        return licenseService.applyLicense(principal.getOrganizationId(), request, principal);
    }
}
