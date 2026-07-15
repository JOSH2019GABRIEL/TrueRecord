package com.recordiq.dto;

import java.time.Instant;
import java.util.UUID;

public record MatchingRuleResponse(UUID id, String name, UUID datasetId, String fieldRulesJson,
                                   double confidenceThreshold, Instant createdAt) {
}