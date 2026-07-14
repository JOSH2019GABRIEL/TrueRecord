package com.recordiq.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        boolean active,
        List<String> roles,
        Instant lastLoginAt,
        Instant createdAt
) {}
