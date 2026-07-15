package com.recordiq.domain.enums;

/**
 * Which external system a Connector talks to. Phase 2 starts with REST_API;
 * additional types are added here as their DataConnector implementations
 * are built (Kobo, CommCare, Google Sheets, DHIS2, ODK, database).
 */
public enum ConnectorType {
    REST_API, DATABASE
}