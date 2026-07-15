package com.recordiq.domain.entity;

import com.recordiq.domain.enums.MatchingJobStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Tracks a single execution of a MatchingRule against a Dataset. */
@Getter
@Setter
@Entity
@Table(name = "matching_jobs")
public class MatchingJob extends TenantAwareEntity {

    @ManyToOne
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @ManyToOne
    @JoinColumn(name = "matching_rule_id", nullable = false)
    private MatchingRule matchingRule;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MatchingJobStatus status = MatchingJobStatus.PENDING;

    @Column(name = "records_compared")
    private Long recordsCompared;

    @Column(name = "candidates_found")
    private Long candidatesFound;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "triggered_by_user_id", nullable = false)
    private java.util.UUID triggeredByUserId;
}