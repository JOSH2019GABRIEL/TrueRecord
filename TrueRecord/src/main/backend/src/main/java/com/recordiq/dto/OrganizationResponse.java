package com.recordiq.dto;

import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String slug,
        String segment,
        boolean active,
        String deploymentMode
) {}
