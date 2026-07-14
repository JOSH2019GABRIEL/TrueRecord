package com.recordiq.domain.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
//import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * A digitally signed license bound to one organization (Spec Section 6.3 / 11).
 * <p>
 * The license is issued offline by RecordIQ (see {@code LicenseIssuerTool}) as a
 * signed JSON payload + RSA signature. This entity stores the *decoded* claims
 * for fast runtime checks, plus the original signed blob for re-verification.
 * The signature is always re-verified against the public key at load time in
 * {@code LicenseService} - the DB row is a cache, not the source of trust.
 */
@Getter
@Setter
@Entity
@Table(name = "licenses")
public class License extends TenantAwareEntity {

    public enum LicenseTier {
        COMMUNITY, PROFESSIONAL, ENTERPRISE, ON_PREMISE, API_OEM
    }

    public enum LicenseStatus {
        ACTIVE, EXPIRED, REVOKED, INVALID_SIGNATURE
    }

    @Column(name = "license_key", nullable = false, unique = true)
    private String licenseKey; // human-referenceable id, e.g. RIQ-2026-XXXXXXXX

    /** Base64-encoded original signed license payload (JSON), kept for re-verification / audit. */
//    @JdbcTypeCode(SqlTypes.JSON)
//    @Column(name = "signed_payload", nullable = false)
//    private String signedPayload;
    @Column(name = "signed_payload", nullable = false, columnDefinition = "text")
    private String signedPayload;

    /** Base64-encoded RSA signature over the payload. */
//    @JdbcTypeCode(SqlTypes.JSON)
//    @Column(name = "signature", nullable = false)
//    private String signature;
    @Column(name = "signature", nullable = false, columnDefinition = "text")
    private String signature;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LicenseTier tier;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LicenseStatus status = LicenseStatus.ACTIVE;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "max_users")
    private Integer maxUsers;

    @Column(name = "max_records")
    private Long maxRecords;

    /** Required for ON_PREMISE tier; must match the deployment host at runtime. */
    @Column(name = "machine_fingerprint")
    private String machineFingerprint;

    @ElementCollection
    @CollectionTable(name = "license_connectors", joinColumns = @JoinColumn(name = "license_id"))
    @Column(name = "connector", nullable = false)
    private Set<String> enabledConnectors = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "license_features", joinColumns = @JoinColumn(name = "license_id"))
    @Column(name = "feature", nullable = false)
    private Set<String> enabledFeatures = new HashSet<>();

    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt;
}
