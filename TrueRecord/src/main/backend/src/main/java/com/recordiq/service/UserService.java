package com.recordiq.service;

import com.recordiq.domain.entity.User;
import com.recordiq.domain.enums.RoleName;
import com.recordiq.dto.CreateUserRequest;
import com.recordiq.dto.UserResponse;
import com.recordiq.exception.DuplicateResourceException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.UserRepository;
import com.recordiq.security.UserPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * User management scoped to the current tenant. Every method here relies on
 * {@link com.recordiq.tenant.TenantContext} being set (via the Hibernate
 * filter) to keep reads tenant-safe, and explicitly stamps
 * {@code organizationId} on writes as a second, defense-in-depth check.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public List<UserResponse> listUsers(UUID organizationId) {
        return userRepository.findAllByOrganizationId(organizationId).stream()
                .map(UserService::toResponse)
                .toList();
    }

    public UserResponse getUser(UUID organizationId, UUID userId) {
        User user = requireUserInOrg(organizationId, userId);
        return toResponse(user);
    }

    @Transactional
    public UserResponse createUser(UUID organizationId, CreateUserRequest request, UserPrincipal actor) {
        String email = request.email().toLowerCase();
        if (userRepository.existsByEmailAndOrganizationId(email, organizationId)) {
            throw new DuplicateResourceException("A user with this email already exists in the organization");
        }

        Set<RoleName> roles = parseRoles(request.roles());

        User user = new User();
        user.setOrganizationId(organizationId);
        user.setEmail(email);
        user.setFullName(request.fullName());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setActive(true);
        user.setRoles(roles);
        user = userRepository.save(user);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "USER_CREATED", "User",
                user.getId().toString(), "{\"email\":\"" + email + "\"}");

        return toResponse(user);
    }

    @Transactional
    public UserResponse updateRoles(UUID organizationId, UUID userId, Set<String> rawRoles, UserPrincipal actor) {
        User user = requireUserInOrg(organizationId, userId);
        Set<RoleName> roles = parseRoles(rawRoles);
        user.setRoles(roles);
        userRepository.save(user);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "USER_ROLES_UPDATED", "User",
                user.getId().toString(), "{\"roles\":\"" + roles + "\"}");

        return toResponse(user);
    }

    @Transactional
    public void setActive(UUID organizationId, UUID userId, boolean active, UserPrincipal actor) {
        User user = requireUserInOrg(organizationId, userId);
        user.setActive(active);
        userRepository.save(user);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(),
                active ? "USER_REACTIVATED" : "USER_DEACTIVATED", "User", user.getId().toString(), null);
    }

    private User requireUserInOrg(UUID organizationId, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.getOrganizationId().equals(organizationId)) {
            // Defense in depth: even though the Hibernate tenant filter should already
            // prevent this from being loadable, never trust a single layer for isolation.
            throw new ResourceNotFoundException("User not found");
        }
        return user;
    }

    private Set<RoleName> parseRoles(Set<String> rawRoles) {
        return rawRoles.stream()
                .map(String::toUpperCase)
                .map(r -> {
                    try {
                        return RoleName.valueOf(r);
                    } catch (IllegalArgumentException e) {
                        throw new com.recordiq.exception.BusinessException(
                                org.springframework.http.HttpStatus.BAD_REQUEST, "Unknown role: " + r);
                    }
                })
                .filter(r -> r != RoleName.PLATFORM_ADMIN) // never assignable via tenant-scoped API
                .collect(Collectors.toSet());
    }

    private static UserResponse toResponse(User user) {
        List<String> roles = user.getRoles().stream().map(Enum::name).sorted(Comparator.naturalOrder()).toList();
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.isActive(),
                roles, user.getLastLoginAt(), user.getCreatedAt());
    }
}
