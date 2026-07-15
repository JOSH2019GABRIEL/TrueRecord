package com.recordiq.controller;

import com.recordiq.dto.ConnectorResponse;
import com.recordiq.dto.CreateConnectorRequest;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.ConnectorService;
import com.recordiq.service.connector.ConnectorPreviewResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/connectors")
public class ConnectorController {

    private final ConnectorService connectorService;

    public ConnectorController(ConnectorService connectorService) {
        this.connectorService = connectorService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ResponseEntity<ConnectorResponse> create(@AuthenticationPrincipal UserPrincipal principal,
                                                    @RequestBody CreateConnectorRequest request) {
        ConnectorResponse response = connectorService.createConnector(principal.getOrganizationId(), request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public List<ConnectorResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return connectorService.listConnectors(principal.getOrganizationId());
    }

    @GetMapping("/{connectorId}")
    public ConnectorResponse get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID connectorId) {
        return connectorService.getConnector(principal.getOrganizationId(), connectorId);
    }

    @PostMapping("/{connectorId}/test")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ConnectorResponse test(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID connectorId) {
        return connectorService.testConnection(principal.getOrganizationId(), connectorId, principal);
    }

    @GetMapping("/{connectorId}/preview")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ConnectorPreviewResult preview(@AuthenticationPrincipal UserPrincipal principal,
                                          @PathVariable UUID connectorId,
                                          @RequestParam(defaultValue = "20") int maxRows) {
        return connectorService.preview(principal.getOrganizationId(), connectorId, maxRows);
    }

    @DeleteMapping("/{connectorId}")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID connectorId) {
        connectorService.deleteConnector(principal.getOrganizationId(), connectorId, principal);
        return ResponseEntity.noContent().build();
    }
}