package com.recordiq.repository;

import com.recordiq.domain.entity.Dataset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DatasetRepository extends JpaRepository<Dataset, UUID> {
    List<Dataset> findAllByProjectId(UUID projectId);
    List<Dataset> findAllByOrganizationId(UUID organizationId);
}
