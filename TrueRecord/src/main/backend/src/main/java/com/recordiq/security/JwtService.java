package com.recordiq.security;

import com.recordiq.config.JwtProperties;
import com.recordiq.domain.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Issues and verifies signed JWT access/refresh tokens.
 * <p>
 * Claims embedded in every access token: subject (user id), organization id,
 * and roles - these are what {@link JwtAuthenticationFilter} uses to populate
 * both the Spring Security context AND {@link com.recordiq.tenant.TenantContext},
 * so tenant scoping and authorization ride on the same signed, tamper-evident
 * token rather than being separately trusted inputs.
 */
@Service
public class JwtService {

    private static final String CLAIM_ORG_ID = "org";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_TOKEN_TYPE = "type";

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.signingKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .issuer(properties.getIssuer())
                .issuedAt(java.util.Date.from(now))
                .expiration(java.util.Date.from(now.plus(properties.getAccessTokenTtlMinutes(), ChronoUnit.MINUTES)))
                .claim(CLAIM_ORG_ID, user.getOrganizationId().toString())
                .claim(CLAIM_ROLES, user.getRoles().stream().map(Enum::name).collect(Collectors.joining(",")))
                .claim(CLAIM_TOKEN_TYPE, "ACCESS")
                .signWith(signingKey)
                .compact();
    }

    public String generateRefreshToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .issuer(properties.getIssuer())
                .issuedAt(java.util.Date.from(now))
                .expiration(java.util.Date.from(now.plus(properties.getRefreshTokenTtlDays(), ChronoUnit.DAYS)))
                .claim(CLAIM_ORG_ID, user.getOrganizationId().toString())
                .claim(CLAIM_TOKEN_TYPE, "REFRESH")
                .signWith(signingKey)
                .compact();
    }

    /** Throws io.jsonwebtoken.JwtException (expired, malformed, bad signature) if invalid. */
    public Claims parseAndValidate(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public UUID extractUserId(Claims claims) {
        return UUID.fromString(claims.getSubject());
    }

    public UUID extractOrganizationId(Claims claims) {
        return UUID.fromString(claims.get(CLAIM_ORG_ID, String.class));
    }

    public List<String> extractRoles(Claims claims) {
        String raw = claims.get(CLAIM_ROLES, String.class);
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return List.of(raw.split(","));
    }

    public boolean isRefreshToken(Claims claims) {
        return "REFRESH".equals(claims.get(CLAIM_TOKEN_TYPE, String.class));
    }
}
