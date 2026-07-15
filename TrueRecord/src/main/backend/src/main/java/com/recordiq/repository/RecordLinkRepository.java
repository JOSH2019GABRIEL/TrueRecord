package com.recordiq.repository;

import com.recordiq.domain.entity.RecordLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RecordLinkRepository extends JpaRepository<RecordLink, UUID> {
    List<RecordLink> findAllByOrganizationIdAndRecordAIdOrRecordBId(UUID organizationId, UUID a, UUID b);
}