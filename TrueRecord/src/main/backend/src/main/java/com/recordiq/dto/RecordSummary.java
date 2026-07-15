package com.recordiq.dto;

import java.util.Map;
import java.util.UUID;

public record RecordSummary(UUID id, long sourceRowNumber, Map<String, String> values, String recordStatus) {
}