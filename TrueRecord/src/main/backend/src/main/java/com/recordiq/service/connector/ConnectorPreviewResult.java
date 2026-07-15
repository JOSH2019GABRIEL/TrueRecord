package com.recordiq.service.connector;

import java.util.List;

public record ConnectorPreviewResult(
        List<String> headers,
        List<List<String>> sampleRows,
        Long estimatedTotalRows // null if the source can't report a total cheaply
) {
}