package com.recordiq.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record DuplicateCandidateResponse(
        UUID id, RecordSummary recordA, RecordSummary recordB,
        double compositeScore, List<Map<String, Object>> matchDetails, String status
) {
}