package com.recordiq.service.connector.database;

public record DatabaseConnectorConfig(
        String jdbcUrl,           // e.g. jdbc:postgresql://host:5432/mydb
        String driverClassName,   // e.g. org.postgresql.Driver
        String previewQuery,      // any SELECT
        String downloadQuery,     // any SELECT - pulled in full on import
        Integer queryTimeoutSeconds
) {
}