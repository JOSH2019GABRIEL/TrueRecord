package com.recordiq.dto;

import com.recordiq.domain.enums.ConnectorType;

import java.util.Map;

/**
 * config/credentials are accepted as loosely-typed maps here and validated/parsed
 * against the specific connector type's expected shape inside ConnectorService -
 * this keeps the request DTO connector-agnostic while each DataConnector owns its
 * own strict shape (RestApiConnectorConfig, etc.).
 */
public record CreateConnectorRequest(
        String name,
        ConnectorType type,
        Map<String, Object> config,
        Map<String, Object> credentials
) {
}