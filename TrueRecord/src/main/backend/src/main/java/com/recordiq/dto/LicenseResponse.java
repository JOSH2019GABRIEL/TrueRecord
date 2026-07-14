package com.recordiq.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record LicenseResponse(
        UUID id,
        String licenseKey,
        String tier,
        String status,
        Instant issuedAt,
        Instant expiresAt,
        Integer maxUsers,
        Long maxRecords,
        Set<String> enabledConnectors,
        Set<String> enabledFeatures,
        boolean machineFingerprintMatches
) {}
