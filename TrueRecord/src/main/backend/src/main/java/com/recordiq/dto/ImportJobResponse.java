package com.recordiq.dto;

import java.time.Instant;
import java.util.UUID;

public record ImportJobResponse(
        UUID id,
        String originalFilename,
        String fileType,
        String status,
        String detectedEncoding,
        Long totalRows,
        Long validRows,
        Long invalidRows,
        String validationErrorsJson,
        UUID datasetId,
        Instant createdAt,
        Instant completedAt,
        String errorMessage
) {}
