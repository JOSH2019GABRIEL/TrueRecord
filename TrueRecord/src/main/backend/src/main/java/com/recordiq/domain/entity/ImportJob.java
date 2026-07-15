package com.recordiq.domain.entity;

import com.recordiq.domain.enums.ImportSourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/**
 * Tracks a single CSV/Excel file upload through detection, validation, and
 * ingestion (Spec Section 6.5, Data Import). Runs asynchronously so the UI
 * never blocks on large files (Design Principle: Async by default).
 */
@Getter
@Setter
@Entity
@Table(name = "import_jobs")
public class ImportJob extends TenantAwareEntity {

    public enum ImportStatus {
        UPLOADED, DETECTING_SCHEMA, VALIDATING, IMPORTING, COMPLETED, FAILED
    }

    public enum FileType {
        CSV, XLSX, XLS
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dataset_id")
    private Dataset dataset;

    @Column(name = "original_filename", nullable = false)
    private String originalFilename;

    @Column(name = "stored_path", nullable = false)
    private String storedPath;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FileType fileType;

    @Column(name = "detected_encoding")
    private String detectedEncoding;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ImportStatus status = ImportStatus.UPLOADED;

    @Column(name = "total_rows")
    private Long totalRows;

    @Column(name = "valid_rows")
    private Long validRows;

    @Column(name = "invalid_rows")
    private Long invalidRows;

    /** JSON array of {row, column, message} validation problems, capped to a reasonable sample size. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "validation_errors_json")
    private String validationErrorsJson;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "uploaded_by_user_id", nullable = false)
    private java.util.UUID uploadedByUserId;

    @Column(name = "error_message")
    private String errorMessage;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false)
    private ImportSourceType sourceType = ImportSourceType.FILE_UPLOAD;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connector_id")
    private Connector connector; // null for FILE_UPLOAD jobs
}
