package com.recordiq.service.connector;

import java.util.List;

public record ConnectorDownloadResult(
        List<String> headers,
        List<List<String>> rows,
        String detectedEncoding
) {
}