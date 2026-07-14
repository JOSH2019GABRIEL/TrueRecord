package com.recordiq.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/**
 * A client organization: a ministry, UN agency, NGO, or health system.
 * This is the tenant root - it is NOT itself tenant-scoped (there's nothing
 * "above" it to scope against). Everything else in the system hangs off an
 * organization_id that ultimately points here.
 */
@Getter
@Setter
@Entity
@Table(name = "organizations", uniqueConstraints = @UniqueConstraint(columnNames = "slug"))
public class Organization extends BaseEntity {

    @Column(nullable = false)
    private String name;

    /** URL/subdomain-safe unique identifier, e.g. "unicef-nigeria". */
    @Column(nullable = false, unique = true)
    private String slug;

    @Column(name = "segment")
    private String segment; // e.g. GOVERNMENT_MINISTRY, UN_AGENCY, IMPLEMENTING_PARTNER, HEALTH_SYSTEM, RESEARCH

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    /** For on-premise deployments: a stable fingerprint of the host machine, checked against the license. */
    @Column(name = "machine_fingerprint")
    private String machineFingerprint;

    @Column(name = "deployment_mode", nullable = false)
    private String deploymentMode = "SAAS"; // SAAS | ON_PREMISE
}
