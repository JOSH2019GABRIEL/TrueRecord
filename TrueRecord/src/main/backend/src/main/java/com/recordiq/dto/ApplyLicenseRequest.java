package com.recordiq.dto;

import jakarta.validation.constraints.NotBlank;

/** The two parts of a signed license file, as issued offline by the LicenseIssuerTool. */
public record ApplyLicenseRequest(
        @NotBlank String signedPayloadBase64,
        @NotBlank String signatureBase64
) {}
