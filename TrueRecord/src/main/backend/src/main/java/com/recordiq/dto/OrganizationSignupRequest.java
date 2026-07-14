package com.recordiq.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OrganizationSignupRequest(
        @NotBlank String organizationName,
        @NotBlank @Size(min = 2, max = 63, message = "slug must be 2-63 characters")
        @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$", message = "slug must be lowercase alphanumeric with hyphens")
        String organizationSlug,
        String segment,
        @NotBlank String adminFullName,
        @NotBlank @Email String adminEmail,
        @NotBlank @Size(min = 10, message = "password must be at least 10 characters")
        String adminPassword
) {}
