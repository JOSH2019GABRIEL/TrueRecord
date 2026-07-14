package com.recordiq.service;

import com.recordiq.config.LicensingProperties;
import com.recordiq.domain.entity.License;
import com.recordiq.domain.entity.Organization;
import com.recordiq.dto.ApplyLicenseRequest;
import com.recordiq.dto.LicenseResponse;
import com.recordiq.exception.LicenseException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.LicenseRepository;
import com.recordiq.repository.OrganizationRepository;
import com.recordiq.repository.UserRepository;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.licensing.LicenseCodec;
import com.recordiq.service.licensing.LicensePayload;
import com.recordiq.service.licensing.LicenseSignatureVerifier;
import com.recordiq.service.licensing.MachineFingerprintService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Applies and enforces signed licenses (Spec Section 6.3, 10, 11).
 * <p>
 * "Applying" a license means: decode + verify signature -&gt; sanity-check the
 * claims against the current organization -&gt; persist. "Enforcing" happens on
 * every gated action ({@link #requireActiveLicense}, {@link #requireUserSlotAvailable},
 * {@link #requireFeature}) by re-verifying the stored signature against the
 * public key every time rather than trusting a boolean flag - a row in the DB
 * is a cache of a fact, not the fact itself.
 */
@Service
public class LicenseService {

    private final LicenseRepository licenseRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final LicenseCodec licenseCodec;
    private final LicenseSignatureVerifier signatureVerifier;
    private final MachineFingerprintService fingerprintService;
    private final LicensingProperties properties;
    private final AuditService auditService;

    public LicenseService(LicenseRepository licenseRepository,
                           OrganizationRepository organizationRepository,
                           UserRepository userRepository,
                           LicenseCodec licenseCodec,
                           LicenseSignatureVerifier signatureVerifier,
                           MachineFingerprintService fingerprintService,
                           LicensingProperties properties,
                           AuditService auditService) {
        this.licenseRepository = licenseRepository;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.licenseCodec = licenseCodec;
        this.signatureVerifier = signatureVerifier;
        this.fingerprintService = fingerprintService;
        this.properties = properties;
        this.auditService = auditService;
    }

    @Transactional
    public LicenseResponse applyLicense(UUID organizationId, ApplyLicenseRequest request, UserPrincipal actor) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));

        byte[] payloadBytes = Base64.getDecoder().decode(request.signedPayloadBase64());
        byte[] signatureBytes = Base64.getDecoder().decode(request.signatureBase64());

        if (!signatureVerifier.verify(payloadBytes, signatureBytes)) {
            throw new LicenseException("License signature is invalid. This license file may be corrupted, "
                    + "tampered with, or issued for a different public key.");
        }

        LicensePayload payload = licenseCodec.fromBytes(payloadBytes);

        if (!payload.organizationId().equals(organizationId.toString())) {
            throw new LicenseException("This license was issued for a different organization");
        }

        License license = new License();
        license.setOrganizationId(organizationId);
        license.setLicenseKey(payload.licenseKey());
        license.setSignedPayload(Base64.getEncoder().encodeToString(payloadBytes));
        license.setSignature(request.signatureBase64());
        license.setTier(License.LicenseTier.valueOf(payload.tier()));
        license.setIssuedAt(Instant.parse(payload.issuedAt()));
        license.setExpiresAt(Instant.parse(payload.expiresAt()));
        license.setMaxUsers(payload.maxUsers());
        license.setMaxRecords(payload.maxRecords());
        license.setMachineFingerprint(payload.machineFingerprint());
        license.setEnabledConnectors(payload.enabledConnectors() != null ? payload.enabledConnectors() : java.util.Set.of());
        license.setEnabledFeatures(payload.enabledFeatures() != null ? payload.enabledFeatures() : java.util.Set.of());
        license.setStatus(license.getExpiresAt().isBefore(Instant.now())
                ? License.LicenseStatus.EXPIRED
                : License.LicenseStatus.ACTIVE);
        license.setLastVerifiedAt(Instant.now());
        license = licenseRepository.save(license);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "LICENSE_APPLIED", "License",
                license.getId().toString(), "{\"licenseKey\":\"" + license.getLicenseKey() + "\",\"tier\":\"" + license.getTier() + "\"}");

        return toResponse(license);
    }

    public LicenseResponse getCurrentLicense(UUID organizationId) {
        License license = licenseRepository
                .findFirstByOrganizationIdAndStatusOrderByIssuedAtDesc(organizationId, License.LicenseStatus.ACTIVE)
                .orElseThrow(() -> new LicenseException("No active license found for this organization"));
        return toResponse(recheck(license));
    }

    /** Throws LicenseException unless the org has a currently valid (signature-verified, unexpired) license. */
    public License requireActiveLicense(UUID organizationId) {
        License license = licenseRepository
                .findFirstByOrganizationIdAndStatusOrderByIssuedAtDesc(organizationId, License.LicenseStatus.ACTIVE)
                .orElseThrow(() -> new LicenseException("No active license for this organization. Contact your RecordIQ representative."));
        return recheck(license);
    }

    /** Enforces Section 6.3 "user limits" - call before provisioning a new user seat. */
    public void requireUserSlotAvailable(UUID organizationId) {
        License license = requireActiveLicense(organizationId);
        if (license.getMaxUsers() == null) {
            return; // unlimited
        }
        long currentActive = userRepository.countByOrganizationIdAndActiveTrue(organizationId);
        if (currentActive >= license.getMaxUsers()) {
            throw new LicenseException("User limit reached for this license (" + license.getMaxUsers()
                    + " active users). Upgrade your plan or deactivate an existing user.");
        }
    }

    /** Enforces Section 6.3 "enabled features" gating (e.g. photo matching, SSO) for later phases. */
    public void requireFeature(UUID organizationId, String featureKey) {
        License license = requireActiveLicense(organizationId);
        if (!license.getEnabledFeatures().contains(featureKey)) {
            throw new LicenseException("The '" + featureKey + "' feature is not enabled on this license.");
        }
    }

    /** Re-verifies signature + expiry + (for on-prem) machine fingerprint every time - never trusts a cached status alone. */
    private License recheck(License license) {
        byte[] payloadBytes = Base64.getDecoder().decode(license.getSignedPayload());
        byte[] signatureBytes = Base64.getDecoder().decode(license.getSignature());

        if (!signatureVerifier.verify(payloadBytes, signatureBytes)) {
            license.setStatus(License.LicenseStatus.INVALID_SIGNATURE);
            licenseRepository.save(license);
            throw new LicenseException("Stored license failed signature re-verification");
        }

        if (license.getExpiresAt().isBefore(Instant.now().minus(properties.getGracePeriodDays(), java.time.temporal.ChronoUnit.DAYS))) {
            license.setStatus(License.LicenseStatus.EXPIRED);
            licenseRepository.save(license);
            throw new LicenseException("License expired on " + license.getExpiresAt());
        }

        if (properties.isEnforceMachineFingerprint() && license.getTier() == License.LicenseTier.ON_PREMISE) {
            if (!fingerprintService.matches(license.getMachineFingerprint())) {
                throw new LicenseException("License machine fingerprint does not match this host. "
                        + "On-premise licenses are bound to a single deployment.");
            }
        }

        license.setLastVerifiedAt(Instant.now());
        return licenseRepository.save(license);
    }

    private LicenseResponse toResponse(License license) {
        boolean fingerprintOk = fingerprintService.matches(license.getMachineFingerprint());
        return new LicenseResponse(license.getId(), license.getLicenseKey(), license.getTier().name(),
                license.getStatus().name(), license.getIssuedAt(), license.getExpiresAt(),
                license.getMaxUsers(), license.getMaxRecords(), license.getEnabledConnectors(),
                license.getEnabledFeatures(), fingerprintOk);
    }
}
