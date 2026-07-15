package com.recordiq.repository;

import com.recordiq.domain.entity.DuplicateCandidate;
import com.recordiq.domain.enums.CandidateReviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DuplicateCandidateRepository extends JpaRepository<DuplicateCandidate, UUID> {
    List<DuplicateCandidate> findAllByOrganizationIdAndMatchingJobIdOrderByCompositeScoreDesc(
            UUID organizationId, UUID matchingJobId);
    Optional<DuplicateCandidate> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<DuplicateCandidate> findAllByOrganizationIdAndRecordAIdInOrRecordBIdInAndStatusNotIn(
            UUID organizationId, List<UUID> recordAIds, List<UUID> recordBIds, List<CandidateReviewStatus> excludedStatuses);
}