package com.recordiq.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A single imported row, stored as a JSON map of canonical-or-raw field name
 * to value. Phase 3 (Field Mapping + Deduplication Engine) is what maps raw
 * columns to canonical fields and runs matching; Phase 1 just needs records
 * durably and correctly landed, one row per record, tenant-isolated.
 */
@Getter
@Setter
@Entity
@Table(name = "records")
public class ImportedRecord extends TenantAwareEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "import_job_id", nullable = false)
    private ImportJob importJob;

    /** 1-based row number in the source file, for traceability back to the original upload. */
    @Column(name = "source_row_number", nullable = false)
    private long sourceRowNumber;

    /** JSON object of column name -> raw string value. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_values_json", nullable = false)
    private String rawValuesJson;

    @Column(name = "is_valid", nullable = false)
    private boolean valid = true;
}
