package com.recordiq.service.connector.rest;

import com.recordiq.domain.enums.RestApiAuthType;

/** Secret REST connector config, parsed from Connector.encryptedCredentials (decrypted). */
public record RestApiCredentials(
        RestApiAuthType authType,
        String username,
        String password,
        String bearerToken,
        String apiKeyHeaderName,
        String apiKeyValue
) {
}