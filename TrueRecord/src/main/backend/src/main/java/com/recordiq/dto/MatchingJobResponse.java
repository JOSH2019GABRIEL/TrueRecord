package com.recordiq.dto;

import java.time.Instant;
import java.util.UUID;

public record MatchingJobResponse(UUID id, UUID datasetId, UUID matchingRuleId, String status,
                                  Long recordsCompared, Long candidatesFound,
                                  Instant startedAt, Instant completedAt, String errorMessage) {
}