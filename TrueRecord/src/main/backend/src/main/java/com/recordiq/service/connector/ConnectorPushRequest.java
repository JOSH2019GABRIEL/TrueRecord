package com.recordiq.service.connector;

import java.util.List;

public record ConnectorPushRequest(
        List<String> headers,
        List<List<String>> rows
) {
}