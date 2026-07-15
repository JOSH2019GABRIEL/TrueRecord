package com.recordiq.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "record_links")
public class RecordLink extends TenantAwareEntity {
    @Column(name = "duplicate_candidate_id", nullable = false)
    private UUID duplicateCandidateId;
    @Column(name = "record_a_id", nullable = false)
    private UUID recordAId;
    @Column(name = "record_b_id", nullable = false)
    private UUID recordBId;
    private String note;
    @Column(name = "linked_by_user_id", nullable = false)
    private UUID linkedByUserId;
    @Column(name = "linked_at", nullable = false)
    private java.time.Instant linkedAt = java.time.Instant.now();
}