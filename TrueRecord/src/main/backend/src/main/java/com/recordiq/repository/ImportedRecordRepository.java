package com.recordiq.repository;

import com.recordiq.domain.entity.ImportedRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface ImportedRecordRepository extends JpaRepository<ImportedRecord, UUID> {
    Page<ImportedRecord> findAllByDatasetId(UUID datasetId, Pageable pageable);
    long countByImportJobId(UUID importJobId);
}
