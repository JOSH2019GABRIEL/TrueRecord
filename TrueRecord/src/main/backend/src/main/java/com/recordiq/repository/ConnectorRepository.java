package com.recordiq.repository;

import com.recordiq.domain.entity.Connector;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConnectorRepository extends JpaRepository<Connector, UUID> {

    List<Connector> findAllByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    Optional<Connector> findByIdAndOrganizationId(UUID id, UUID organizationId);
}