package com.recordiq.service.connector;

/**
 * Common interface every external connector implements (Spec Section 6, Module 4:
 * "Connector Engine" - connect, authenticate, testConnection, preview, download,
 * upload, push, disconnect). "Connect" and "authenticate" are collapsed into
 * testConnection here: for stateless connectors (REST API, most of Kobo/CommCare/
 * ODK) there's no separate "session" to hold open between calls, so verifying
 * credentials IS connecting. Stateful connectors (e.g. an OAuth-based Google
 * Sheets connector needing token refresh) can still implement this interface;
 * "connecting" just means producing a usable, possibly-refreshed credential set
 * before the operation runs.
 * <p>
 * Config and credentials are passed as raw JSON strings (as stored on
 * {@link com.recordiq.domain.entity.Connector}) rather than a shared config
 * class, since each connector type's shape is different. Each implementation is
 * responsible for parsing its own expected shape and throwing
 * {@link com.recordiq.exception.ConnectorException} with a clear message if the
 * shape is wrong.
 */
public interface DataConnector {

    com.recordiq.domain.enums.ConnectorType getType();

    /** Verifies the connector's config+credentials actually work against the live external system. */
    ConnectorTestResult testConnection(String configJson, String credentialsJson);

    /** Fetches a small sample (headers + up to maxRows) without pulling the full dataset. */
    ConnectorPreviewResult preview(String configJson, String credentialsJson, int maxRows);

    /** Fetches the full dataset the connector is configured to pull. */
    ConnectorDownloadResult download(String configJson, String credentialsJson);

    /** Pushes a cleaned/deduplicated dataset back to the external system, if the connector supports it. */
    void push(String configJson, String credentialsJson, ConnectorPushRequest request);

    /** Releases any held session/token state. No-op for stateless connectors like plain REST API. */
    void disconnect(String configJson, String credentialsJson);
}