package com.recordiq.controller;

import com.recordiq.domain.entity.AuditLog;
import com.recordiq.repository.AuditLogRepository;
import com.recordiq.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only. There is deliberately no update/delete exposed anywhere for
 * audit logs - see {@link AuditLogRepository}.
 */
@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditController {

    private final AuditLogRepository auditLogRepository;

    public AuditController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public record AuditLogResponse(UUID id, String actorEmail, String action, String entityType,
                                    String entityId, String detailsJson, String ipAddress, Instant occurredAt) {}

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuditLogResponse> list(@AuthenticationPrincipal UserPrincipal principal,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "50") int size) {
        Page<AuditLog> results = auditLogRepository.findAllByOrganizationIdOrderByOccurredAtDesc(
                principal.getOrganizationId(), PageRequest.of(page, Math.min(size, 200)));
        return results.map(a -> new AuditLogResponse(a.getId(), a.getActorEmail(), a.getAction(), a.getEntityType(),
                        a.getEntityId(), a.getDetailsJson(), a.getIpAddress(), a.getOccurredAt()))
                .getContent();
    }
}
