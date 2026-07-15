package com.recordiq.service;

import com.recordiq.domain.entity.Organization;
import com.recordiq.domain.entity.User;
import com.recordiq.dto.AuthResponse;
import com.recordiq.dto.LoginRequest;
import com.recordiq.exception.AccountLockedException;
import com.recordiq.exception.InvalidCredentialsException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.OrganizationRepository;
import com.recordiq.repository.UserRepository;
import com.recordiq.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Handles credential verification, JWT issuance, and basic brute-force
 * protection (progressive lockout). Deliberately does NOT rely on
 * {@link com.recordiq.tenant.TenantContext} - at login time the caller isn't
 * authenticated yet, so organization is resolved explicitly from the slug
 * supplied in the request.
 */
@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(UserRepository userRepository,
                        OrganizationRepository organizationRepository,
                        PasswordEncoder passwordEncoder,
                        JwtService jwtService,
                        AuditService auditService) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        Organization org = organizationRepository.findBySlug(request.organizationSlug())
                .filter(Organization::isActive)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid organization, email, or password"));

        User user = userRepository.findByEmailAndOrganizationId(request.email(), org.getId())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid organization, email, or password"));

        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            throw new AccountLockedException("Account is temporarily locked due to repeated failed login attempts");
        }

        if (!user.isActive()) {
            throw new InvalidCredentialsException("Invalid organization, email, or password");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            registerFailedAttempt(user);
            throw new InvalidCredentialsException("Invalid organization, email, or password");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        auditService.record(org.getId(), user.getId(), user.getEmail(), "USER_LOGIN", "User", user.getId().toString(), null);

        return buildAuthResponse(user, org);
    }

    @Transactional
    public AuthResponse refresh(String refreshToken) {
        Claims claims;
        try {
            claims = jwtService.parseAndValidate(refreshToken);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidCredentialsException("Invalid or expired refresh token");
        }
        if (!jwtService.isRefreshToken(claims)) {
            throw new InvalidCredentialsException("Not a refresh token");
        }

        UUID userId = jwtService.extractUserId(claims);
        User user = userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new InvalidCredentialsException("User no longer active"));
        Organization org = organizationRepository.findById(user.getOrganizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        return buildAuthResponse(user, org);
    }

    private void registerFailedAttempt(User user) {
        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(Instant.now().plus(LOCKOUT_MINUTES, ChronoUnit.MINUTES));
//            user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(LOCKOUT_MINUTES)));
        }
        userRepository.save(user);
    }

    private AuthResponse buildAuthResponse(User user, Organization org) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);
        List<String> roles = user.getRoles().stream()
                .map(Enum::name)
                .sorted(Comparator.naturalOrder())
                .toList();
        return new AuthResponse(accessToken, refreshToken, user.getId(), user.getEmail(), user.getFullName(),
                org.getId(), org.getName(), roles);
    }
}
