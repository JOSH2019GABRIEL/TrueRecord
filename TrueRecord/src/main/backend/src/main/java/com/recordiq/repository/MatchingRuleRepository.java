package com.recordiq.repository;

import com.recordiq.domain.entity.MatchingRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MatchingRuleRepository extends JpaRepository<MatchingRule, UUID> {
    List<MatchingRule> findAllByOrganizationIdAndDatasetIdOrderByCreatedAtDesc(UUID organizationId, UUID datasetId);
    Optional<MatchingRule> findByIdAndOrganizationId(UUID id, UUID organizationId);
}