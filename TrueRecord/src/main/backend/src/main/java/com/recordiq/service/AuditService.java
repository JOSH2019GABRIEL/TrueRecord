package com.recordiq.service;

import com.recordiq.domain.entity.AuditLog;
import com.recordiq.repository.AuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

/**
 * Single write-path for audit entries, per the "Auditable by construction"
 * design principle. Every service that changes state calls this rather than
 * writing AuditLog rows itself, so the shape and required fields stay
 * consistent and no state-changing path can accidentally skip logging.
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void record(UUID organizationId, UUID actorUserId, String actorEmail, String action,
                        String entityType, String entityId, String detailsJson) {
        AuditLog log = new AuditLog();
        log.setOrganizationId(organizationId);
        log.setActorUserId(actorUserId);
        log.setActorEmail(actorEmail);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetailsJson(detailsJson);
        log.setIpAddress(currentRequestIp());
        auditLogRepository.save(log);
    }

    private String currentRequestIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return null;
            HttpServletRequest request = attrs.getRequest();
            String forwardedFor = request.getHeader("X-Forwarded-For");
            return (forwardedFor != null && !forwardedFor.isBlank())
                    ? forwardedFor.split(",")[0].trim()
                    : request.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }
}
