package com.recordiq.domain.entity;

import com.recordiq.domain.enums.ConnectorStatus;
import com.recordiq.domain.enums.ConnectorType;
import com.recordiq.security.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * A configured connection to an external data source (Spec Section 6, Module 4:
 * "Connector Engine"). One row per connection a customer has set up (e.g. "Kobo -
 * Vaccination Campaign 2026"), scoped to their organization.
 * <p>
 * Config vs credentials are deliberately split into two columns:
 * <ul>
 *   <li>{@code configJson} - non-secret settings (base URL, endpoint paths, headers
 *       to send). Safe to return in API responses and to log.</li>
 *   <li>{@code encryptedCredentials} - secrets (passwords, tokens, API keys),
 *       encrypted at rest via {@link EncryptedStringConverter} and NEVER returned
 *       from the API once set.</li>
 * </ul>
 * Note {@code encryptedCredentials} is stored as {@code text}, not json - the
 * stored value is base64 ciphertext, not JSON, so a json column type would reject
 * it (the same mistake was made and fixed on the license-signature columns).
 */
@Getter
@Setter
@Entity
@Table(name = "connectors")
public class Connector extends TenantAwareEntity {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ConnectorType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ConnectorStatus status = ConnectorStatus.PENDING_TEST;

    /** Non-secret configuration, shape depends on {@link #type}. Safe to expose via API. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_json", nullable = false)
    private String configJson;

    /** Secret configuration, shape depends on {@link #type}. Encrypted at rest. Never returned via API. */
    @Convert(converter = EncryptedStringConverter.class)
    @Column(name = "encrypted_credentials", nullable = false, columnDefinition = "text")
    private String encryptedCredentials;

    @Column(name = "last_tested_at")
    private Instant lastTestedAt;

    @Column(name = "last_test_success")
    private Boolean lastTestSuccess;

    @Column(name = "last_test_message", columnDefinition = "text")
    private String lastTestMessage;

    @Column(name = "created_by_user_id", nullable = false)
    private UUID createdByUserId;
}