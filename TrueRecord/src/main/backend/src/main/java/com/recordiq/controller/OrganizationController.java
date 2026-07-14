package com.recordiq.controller;

import com.recordiq.dto.OrganizationResponse;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.OrganizationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping("/current")
    public OrganizationResponse getCurrent(@AuthenticationPrincipal UserPrincipal principal) {
        return organizationService.getById(principal.getOrganizationId());
    }
}
