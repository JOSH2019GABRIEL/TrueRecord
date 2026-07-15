package com.recordiq.repository;

import com.recordiq.domain.entity.MatchingJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MatchingJobRepository extends JpaRepository<MatchingJob, UUID> {
    Optional<MatchingJob> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<MatchingJob> findAllByOrganizationIdAndDatasetIdOrderByCreatedAtDesc(UUID organizationId, UUID datasetId);
}