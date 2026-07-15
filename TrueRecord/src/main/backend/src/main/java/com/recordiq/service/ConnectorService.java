package com.recordiq.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.entity.Connector;
import com.recordiq.domain.enums.ConnectorStatus;
import com.recordiq.dto.ConnectorResponse;
import com.recordiq.dto.CreateConnectorRequest;
import com.recordiq.exception.ConnectorException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.ConnectorRepository;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.connector.ConnectorPreviewResult;
import com.recordiq.service.connector.ConnectorRegistry;
import com.recordiq.service.connector.ConnectorTestResult;
import com.recordiq.service.connector.DataConnector;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ConnectorService {

    private final ConnectorRepository connectorRepository;
    private final ConnectorRegistry connectorRegistry;
    private final LicenseService licenseService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ConnectorService(ConnectorRepository connectorRepository,
                            ConnectorRegistry connectorRegistry,
                            LicenseService licenseService,
                            AuditService auditService) {
        this.connectorRepository = connectorRepository;
        this.connectorRegistry = connectorRegistry;
        this.licenseService = licenseService;
        this.auditService = auditService;
    }

    @Transactional
    public ConnectorResponse createConnector(UUID organizationId, CreateConnectorRequest request, UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);

        if (request.name() == null || request.name().isBlank()) {
            throw new ConnectorException("Connector name is required");
        }
        if (request.type() == null) {
            throw new ConnectorException("Connector type is required");
        }

        Connector connector = new Connector();
        connector.setOrganizationId(organizationId);
        connector.setName(request.name());
        connector.setType(request.type());
        connector.setStatus(ConnectorStatus.PENDING_TEST);
        connector.setConfigJson(toJson(request.config(), "config"));
        connector.setEncryptedCredentials(toJson(request.credentials(), "credentials"));
        connector.setCreatedByUserId(actor.getUserId());

        connector = connectorRepository.save(connector);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CONNECTOR_CREATED",
                "Connector", connector.getId().toString(),
                "{\"name\":\"" + connector.getName() + "\",\"type\":\"" + connector.getType() + "\"}");

        return toResponse(connector);
    }

    public List<ConnectorResponse> listConnectors(UUID organizationId) {
        return connectorRepository.findAllByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
                .map(this::toResponse)
                .toList();
    }

    public ConnectorResponse getConnector(UUID organizationId, UUID connectorId) {
        return toResponse(requireConnectorInOrg(organizationId, connectorId));
    }

    @Transactional
    public ConnectorResponse testConnection(UUID organizationId, UUID connectorId, UserPrincipal actor) {
        Connector connector = requireConnectorInOrg(organizationId, connectorId);
        DataConnector impl = connectorRegistry.get(connector.getType());

        ConnectorTestResult result = impl.testConnection(connector.getConfigJson(), connector.getEncryptedCredentials());

        connector.setLastTestedAt(Instant.now());
        connector.setLastTestSuccess(result.success());
        connector.setLastTestMessage(result.message());
        connector.setStatus(result.success() ? ConnectorStatus.CONNECTED : ConnectorStatus.ERROR);
        connector = connectorRepository.save(connector);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CONNECTOR_TESTED",
                "Connector", connector.getId().toString(),
                "{\"success\":" + result.success() + "}");

        return toResponse(connector);
    }

    public ConnectorPreviewResult preview(UUID organizationId, UUID connectorId, int maxRows) {
        Connector connector = requireConnectorInOrg(organizationId, connectorId);
        DataConnector impl = connectorRegistry.get(connector.getType());
        return impl.preview(connector.getConfigJson(), connector.getEncryptedCredentials(), maxRows);
    }

    @Transactional
    public void deleteConnector(UUID organizationId, UUID connectorId, UserPrincipal actor) {
        Connector connector = requireConnectorInOrg(organizationId, connectorId);
        DataConnector impl = connectorRegistry.get(connector.getType());

        try {
            impl.disconnect(connector.getConfigJson(), connector.getEncryptedCredentials());
        } catch (Exception e) {
            // Disconnect is best-effort cleanup (e.g. token revocation) - don't block deletion on it.
        }

        connectorRepository.delete(connector);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CONNECTOR_DELETED",
                "Connector", connectorId.toString(), "{\"name\":\"" + connector.getName() + "\"}");
    }

    private Connector requireConnectorInOrg(UUID organizationId, UUID connectorId) {
        return connectorRepository.findByIdAndOrganizationId(connectorId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Connector not found"));
    }

    private String toJson(Object value, String fieldLabel) {
        try {
            return objectMapper.writeValueAsString(value != null ? value : java.util.Map.of());
        } catch (Exception e) {
            throw new ConnectorException("Invalid " + fieldLabel + " payload: " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private ConnectorResponse toResponse(Connector connector) {
        java.util.Map<String, Object> config;
        try {
            config = objectMapper.readValue(connector.getConfigJson(), java.util.Map.class);
        } catch (Exception e) {
            config = java.util.Map.of();
        }
        return new ConnectorResponse(
                connector.getId(),
                connector.getName(),
                connector.getType(),
                connector.getStatus().name(),
                config,
                connector.getLastTestedAt(),
                connector.getLastTestSuccess(),
                connector.getLastTestMessage(),
                connector.getCreatedAt()
        );
    }
}