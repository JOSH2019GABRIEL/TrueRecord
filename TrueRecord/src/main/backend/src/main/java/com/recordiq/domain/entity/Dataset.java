package com.recordiq.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * A Dataset is the logical destination table that one or more Imports load
 * records into (e.g. "Beneficiaries - Q3 Enrollment"). Deduplication and
 * matching (Phase 3) run against a Dataset's records; Phase 1 only creates
 * the container and detected schema.
 */
@Getter
@Setter
@Entity
@Table(name = "datasets")
public class Dataset extends TenantAwareEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false)
    private String name;

    /** JSON array of detected column names/types from the most recent import, e.g. [{"name":"full_name","type":"STRING"}]. */
    @Column(name = "schema_json", columnDefinition = "text")
    private String schemaJson;

    @Column(name = "record_count", nullable = false)
    private long recordCount = 0;
}
