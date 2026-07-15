package com.recordiq.repository;

import com.recordiq.domain.entity.ImportedRecord;
import com.recordiq.domain.enums.RecordStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ImportedRecordRepository extends JpaRepository<ImportedRecord, UUID> {
    Page<ImportedRecord> findAllByDatasetId(UUID datasetId, Pageable pageable);
    long countByImportJobId(UUID importJobId);

    List<ImportedRecord> findAllByOrganizationIdAndDatasetIdAndValidTrue(UUID organizationId, UUID datasetId);

    Optional<ImportedRecord> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<ImportedRecord> findAllByIdInAndOrganizationId(List<UUID> ids, UUID organizationId);

    Page<ImportedRecord> findAllByOrganizationIdAndDatasetIdAndRecordStatusIn(
            UUID organizationId, UUID datasetId, List<RecordStatus> statuses, Pageable pageable);

    long countByOrganizationIdAndDatasetIdAndRecordStatus(UUID organizationId, UUID datasetId, RecordStatus status);

    List<ImportedRecord> findAllByOrganizationIdAndDatasetIdAndValidTrueAndRecordStatus(
            UUID organizationId, UUID datasetId, RecordStatus recordStatus);
}
