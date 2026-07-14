package com.recordiq.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable audit record. Full Audit Trail module (search/reporting UI) is
 * Section 6.12 and lands in a later phase; Phase 1 establishes the
 * "auditable by construction" design principle from day one by writing every
 * state-changing action (login, user create/update, license verification,
 * import) through {@code AuditService} rather than bolting logging on later.
 * Rows are append-only: no update/delete repository methods are exposed.
 */
@Getter
@Setter
@Entity
@Table(name = "audit_logs")
public class AuditLog extends TenantAwareEntity {

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_email")
    private String actorEmail;

    /** e.g. "USER_LOGIN", "USER_CREATED", "IMPORT_STARTED", "LICENSE_VERIFIED". */
    @Column(name = "action", nullable = false)
    private String action;

    /** e.g. "User", "ImportJob", "License". */
    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private String entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "details_json")
    private String detailsJson;

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt = Instant.now();
}
