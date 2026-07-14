package com.recordiq.dto;

import java.util.List;
import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        UUID userId,
        String email,
        String fullName,
        UUID organizationId,
        String organizationName,
        List<String> roles
) {}
