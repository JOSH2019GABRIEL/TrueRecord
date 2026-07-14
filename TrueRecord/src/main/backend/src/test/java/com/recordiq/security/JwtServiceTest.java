package com.recordiq.security;

import com.recordiq.config.JwtProperties;
import com.recordiq.domain.entity.User;
import com.recordiq.domain.enums.RoleName;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private User user;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret("test-secret-key-that-is-long-enough-for-hs256-signing-0000000000");
        props.setAccessTokenTtlMinutes(30);
        props.setRefreshTokenTtlDays(7);
        props.setIssuer("recordiq-test");
        jwtService = new JwtService(props);

        user = new User();
        user.setId(UUID.randomUUID());
        user.setOrganizationId(UUID.randomUUID());
        user.setEmail("admin@example.org");
        user.setRoles(Set.of(RoleName.ADMIN));
    }

    @Test
    void accessTokenRoundTripsClaims() {
        String token = jwtService.generateAccessToken(user);
        Claims claims = jwtService.parseAndValidate(token);

        assertEquals(user.getId(), jwtService.extractUserId(claims));
        assertEquals(user.getOrganizationId(), jwtService.extractOrganizationId(claims));
        assertTrue(jwtService.extractRoles(claims).contains("ADMIN"));
        assertFalse(jwtService.isRefreshToken(claims));
    }

    @Test
    void refreshTokenIsFlaggedDistinctly() {
        String token = jwtService.generateRefreshToken(user);
        Claims claims = jwtService.parseAndValidate(token);

        assertTrue(jwtService.isRefreshToken(claims));
        assertEquals(user.getId(), jwtService.extractUserId(claims));
    }
}
