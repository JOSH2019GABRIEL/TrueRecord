package com.recordiq.dto;

import com.recordiq.domain.enums.ConnectorType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Deliberately excludes credentials entirely - never echo secrets back through the API. */
public record ConnectorResponse(
        UUID id,
        String name,
        ConnectorType type,
        String status,
        Map<String, Object> config,
        Instant lastTestedAt,
        Boolean lastTestSuccess,
        String lastTestMessage,
        Instant createdAt
) {
}