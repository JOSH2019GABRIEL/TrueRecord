package com.recordiq.controller;

import com.recordiq.dto.AuthResponse;
import com.recordiq.dto.LoginRequest;
import com.recordiq.dto.OrganizationSignupRequest;
import com.recordiq.dto.RefreshRequest;
import com.recordiq.service.AuthService;
import com.recordiq.service.OrganizationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final OrganizationService organizationService;

    public AuthController(AuthService authService, OrganizationService organizationService) {
        this.authService = authService;
        this.organizationService = organizationService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    /** Self-service tenant onboarding: creates the Organization + its first ADMIN user. */
    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody OrganizationSignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(organizationService.signup(request));
    }
}
