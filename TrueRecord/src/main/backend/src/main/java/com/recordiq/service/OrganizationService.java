package com.recordiq.service;

import com.recordiq.domain.entity.Organization;
import com.recordiq.domain.entity.User;
import com.recordiq.domain.enums.RoleName;
import com.recordiq.dto.AuthResponse;
import com.recordiq.dto.OrganizationResponse;
import com.recordiq.dto.OrganizationSignupRequest;
import com.recordiq.exception.DuplicateResourceException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.OrganizationRepository;
import com.recordiq.repository.UserRepository;
import com.recordiq.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Self-service tenant onboarding: creates a new Organization and its first
 * ADMIN user in one transaction. This is the "Organization & Multi-Tenancy"
 * scaffolding from Section 6.2 - every subsequent user, project, dataset,
 * import, and license attaches to the organization created here.
 */
@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public OrganizationService(OrganizationRepository organizationRepository,
                                UserRepository userRepository,
                                PasswordEncoder passwordEncoder,
                                JwtService jwtService,
                                AuditService auditService) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse signup(OrganizationSignupRequest request) {
        if (organizationRepository.existsBySlug(request.organizationSlug())) {
            throw new DuplicateResourceException("Organization slug '" + request.organizationSlug() + "' is already taken");
        }

        Organization org = new Organization();
        org.setName(request.organizationName());
        org.setSlug(request.organizationSlug());
        org.setSegment(request.segment());
        org.setActive(true);
        org.setDeploymentMode("SAAS");
        org = organizationRepository.save(org);

        User admin = new User();
        admin.setOrganizationId(org.getId());
        admin.setEmail(request.adminEmail().toLowerCase());
        admin.setFullName(request.adminFullName());
        admin.setPasswordHash(passwordEncoder.encode(request.adminPassword()));
        admin.setActive(true);
        admin.setRoles(Set.of(RoleName.ADMIN));
        admin = userRepository.save(admin);

        auditService.record(org.getId(), admin.getId(), admin.getEmail(), "ORGANIZATION_CREATED", "Organization", org.getId().toString(),
                "{\"slug\":\"" + org.getSlug() + "\"}");
        auditService.record(org.getId(), admin.getId(), admin.getEmail(), "USER_CREATED", "User", admin.getId().toString(),
                "{\"reason\":\"initial admin on signup\"}");

        String accessToken = jwtService.generateAccessToken(admin);
        String refreshToken = jwtService.generateRefreshToken(admin);
        List<String> roles = admin.getRoles().stream().map(Enum::name).sorted(Comparator.naturalOrder()).toList();
        return new AuthResponse(accessToken, refreshToken, admin.getId(), admin.getEmail(), admin.getFullName(),
                org.getId(), org.getName(), roles);
    }

    public OrganizationResponse getById(UUID organizationId) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
        return toResponse(org);
    }

    public static OrganizationResponse toResponse(Organization org) {
        return new OrganizationResponse(org.getId(), org.getName(), org.getSlug(), org.getSegment(),
                org.isActive(), org.getDeploymentMode());
    }
}
