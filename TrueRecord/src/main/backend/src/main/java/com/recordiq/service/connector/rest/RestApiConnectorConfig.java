package com.recordiq.service.connector.rest;

import java.util.Map;

/** Non-secret REST connector config, parsed from Connector.configJson. */
public record RestApiConnectorConfig(
        String baseUrl,
        String previewPath,
        String downloadPath,
        String pushPath,          // nullable - push is optional for a given connector
        String dataPath,          // dot-notation path to the array of records in the response, "" for root array
        Map<String, String> staticHeaders,
        Integer timeoutSeconds    // nullable - falls back to recordiq.connectors.http-timeout-seconds
) {
}