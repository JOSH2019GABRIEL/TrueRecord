package com.recordiq.domain.entity;

import com.recordiq.domain.enums.RecordStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "record_status", nullable = false)
    private RecordStatus recordStatus = RecordStatus.ACTIVE;

    /** Set only when recordStatus == MERGED - points at the surviving record. */
    @Column(name = "merged_into_record_id")
    private UUID mergedIntoRecordId;

    /** Assigned by UniqueIdService the first time this record survives a merge. Null until then. */
    @Column(name = "deduplicated_id")
    private String deduplicatedId;
}