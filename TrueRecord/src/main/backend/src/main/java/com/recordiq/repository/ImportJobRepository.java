package com.recordiq.repository;

import com.recordiq.domain.entity.ImportJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ImportJobRepository extends JpaRepository<ImportJob, UUID> {
    List<ImportJob> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
}
