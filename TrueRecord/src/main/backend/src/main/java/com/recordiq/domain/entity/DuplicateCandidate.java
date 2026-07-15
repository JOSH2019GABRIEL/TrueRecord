package com.recordiq.domain.entity;

import com.recordiq.domain.enums.CandidateReviewStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A scored candidate duplicate pair produced by a MatchingJob (Spec data model:
 * "duplicate_groups" / feeds "review_queue"). Deliberately a pair, not an
 * n-ary group, for this MVP - the Review Queue module can cluster overlapping
 * pairs into transitive groups at review time if needed.
 */
@Getter
@Setter
@Entity
@Table(name = "duplicate_candidates")
public class DuplicateCandidate extends TenantAwareEntity {

    @ManyToOne
    @JoinColumn(name = "matching_job_id", nullable = false)
    private MatchingJob matchingJob;

    @Column(name = "record_a_id", nullable = false)
    private java.util.UUID recordAId; // ImportedRecord.id

    @Column(name = "record_b_id", nullable = false)
    private java.util.UUID recordBId; // ImportedRecord.id

    @Column(name = "composite_score", nullable = false)
    private double compositeScore;

    /** JSON array of CompositeMatchScorer.FieldScoreDetail - what drove the score, for reviewer transparency. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "match_details_json", nullable = false)
    private String matchDetailsJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CandidateReviewStatus status = CandidateReviewStatus.PENDING_REVIEW;
}