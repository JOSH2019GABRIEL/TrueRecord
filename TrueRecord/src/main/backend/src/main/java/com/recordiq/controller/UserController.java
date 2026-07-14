package com.recordiq.controller;

import com.recordiq.dto.CreateUserRequest;
import com.recordiq.dto.UpdateUserRolesRequest;
import com.recordiq.dto.UserResponse;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.LicenseService;
import com.recordiq.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * All endpoints here operate implicitly on the caller's own organization
 * (taken from the JWT via {@link UserPrincipal}), never from a path
 * parameter - there is no way to pass another tenant's id in and have it
 * matter, which is deliberate.
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final LicenseService licenseService;

    public UserController(UserService userService, LicenseService licenseService) {
        this.userService = userService;
        this.licenseService = licenseService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public List<UserResponse> listUsers(@AuthenticationPrincipal UserPrincipal principal) {
        return userService.listUsers(principal.getOrganizationId());
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public UserResponse getUser(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID userId) {
        return userService.getUser(principal.getOrganizationId(), userId);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> createUser(@AuthenticationPrincipal UserPrincipal principal,
                                                     @Valid @RequestBody CreateUserRequest request) {
        licenseService.requireUserSlotAvailable(principal.getOrganizationId());
        UserResponse created = userService.createUser(principal.getOrganizationId(), request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{userId}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateRoles(@AuthenticationPrincipal UserPrincipal principal,
                                     @PathVariable UUID userId,
                                     @Valid @RequestBody UpdateUserRolesRequest request) {
        return userService.updateRoles(principal.getOrganizationId(), userId, request.roles(), principal);
    }

    @PostMapping("/{userId}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivate(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID userId) {
        userService.setActive(principal.getOrganizationId(), userId, false, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{userId}/reactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> reactivate(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID userId) {
        licenseService.requireUserSlotAvailable(principal.getOrganizationId());
        userService.setActive(principal.getOrganizationId(), userId, true, principal);
        return ResponseEntity.noContent().build();
    }
}
