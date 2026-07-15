package com.recordiq.domain.entity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.enums.BlockingStrategy;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Persisted matching configuration: which fields to compare, with what
 * algorithm and weight, and the confidence threshold above which a pair
 * becomes a review candidate (Spec Section 6, Module 7: "Deduplication Engine").
 */
@Getter
@Setter
@Entity
@Table(name = "matching_rules")
public class MatchingRule extends TenantAwareEntity {

    @ManyToOne
    @JoinColumn(name = "dataset_id", nullable = false)
    private Dataset dataset;

    @Column(nullable = false)
    private String name;

    /** JSON array of FieldMatchRule. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "field_rules_json", nullable = false)
    private String fieldRulesJson;

    @Column(name = "confidence_threshold", nullable = false)
    private double confidenceThreshold = 0.75;

    @Column(name = "created_by_user_id", nullable = false)
    private java.util.UUID createdByUserId;

    private String blockingField;                 // nullable - source column to block on
    @Enumerated(EnumType.STRING)
    private BlockingStrategy blockingStrategy = BlockingStrategy.NONE;
    private Integer blockingPrefixLength;          // only used by FIRST_N_CHARS
}