package com.recordiq.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A project groups datasets/imports within an organization, e.g. "2026 Cash
 * Transfer Beneficiary Registration" or "Facility Patient Master Index".
 * Full Project & Source data model (connectors, columns) lands in Phase 2;
 * Phase 1 only needs the entity to exist so imports have somewhere to attach.
 */
@Getter
@Setter
@Entity
@Table(name = "projects")
public class Project extends TenantAwareEntity {

    @Column(nullable = false)
    private String name;

    @Column
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
