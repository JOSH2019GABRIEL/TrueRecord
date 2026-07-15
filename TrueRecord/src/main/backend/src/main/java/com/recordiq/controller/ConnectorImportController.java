package com.recordiq.controller;

import com.recordiq.dto.ImportJobResponse;
import com.recordiq.dto.StartConnectorImportRequest;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.ImportService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/connectors/{connectorId}/import")
public class ConnectorImportController {

    private final ImportService importService;

    public ConnectorImportController(ImportService importService) {
        this.importService = importService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ResponseEntity<ImportJobResponse> importNow(@AuthenticationPrincipal UserPrincipal principal,
                                                       @PathVariable UUID connectorId,
                                                       @RequestBody StartConnectorImportRequest request) {
        var response = importService.startImportFromConnector(principal.getOrganizationId(), connectorId,
                request.projectId(), request.datasetId(), request.newDatasetName(), principal);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }
}