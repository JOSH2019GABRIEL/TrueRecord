package com.recordiq.service.licensing;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Set;

/**
 * The plaintext JSON structure that gets signed to produce a license file.
 * Field order matters for reproducible canonical serialization -
 * {@link LicenseCodec} always serializes in declaration order.
 */
public record LicensePayload(
        @JsonProperty("licenseKey") String licenseKey,
        @JsonProperty("organizationId") String organizationId,
        @JsonProperty("organizationSlug") String organizationSlug,
        @JsonProperty("tier") String tier,
        @JsonProperty("issuedAt") String issuedAt,
        @JsonProperty("expiresAt") String expiresAt,
        @JsonProperty("maxUsers") Integer maxUsers,
        @JsonProperty("maxRecords") Long maxRecords,
        @JsonProperty("machineFingerprint") String machineFingerprint,
        @JsonProperty("enabledConnectors") Set<String> enabledConnectors,
        @JsonProperty("enabledFeatures") Set<String> enabledFeatures
) {}
