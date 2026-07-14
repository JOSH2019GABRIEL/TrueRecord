package com.recordiq.repository;

import com.recordiq.domain.entity.License;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LicenseRepository extends JpaRepository<License, UUID> {
    List<License> findAllByOrganizationIdOrderByIssuedAtDesc(UUID organizationId);
    Optional<License> findByLicenseKey(String licenseKey);

    /** Most recent ACTIVE license for a tenant - what LicenseService checks on every gated request. */
    Optional<License> findFirstByOrganizationIdAndStatusOrderByIssuedAtDesc(UUID organizationId, License.LicenseStatus status);
}
