package com.recordiq.controller;

import com.recordiq.dto.ImportJobResponse;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.ImportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/imports")
public class ImportController {

    private final ImportService importService;

    public ImportController(ImportService importService) {
        this.importService = importService;
    }

    @PostMapping(consumes = "multipart/form-data")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ResponseEntity<ImportJobResponse> upload(@AuthenticationPrincipal UserPrincipal principal,
                                                      @RequestParam UUID projectId,
                                                      @RequestParam(required = false) UUID datasetId,
                                                      @RequestParam(required = false) String newDatasetName,
                                                      @RequestParam("file") MultipartFile file) {
        ImportJobResponse response = importService.startImport(
                principal.getOrganizationId(), projectId, datasetId, newDatasetName, file, principal);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping("/{importJobId}")
    public ImportJobResponse getStatus(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID importJobId) {
        return importService.getStatus(principal.getOrganizationId(), importJobId);
    }

    @GetMapping
    public List<ImportJobResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return importService.listImports(principal.getOrganizationId());
    }
}
