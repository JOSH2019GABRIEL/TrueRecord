package com.recordiq.domain.enums;

/**
 * Platform roles, per spec Section 6.1 (Authentication & RBAC) and Section 10.
 * A user may hold more than one role within their organization.
 * <p>
 * {@link #PLATFORM_ADMIN} is a special cross-tenant role reserved for RecordIQ
 * operators (license issuance, organization onboarding). It is never assigned
 * within a normal tenant and is excluded from tenant-scoped RBAC checks.
 */
public enum RoleName {
    PLATFORM_ADMIN,
    ADMIN,
    DATA_MANAGER,
    REVIEWER,
    VIEWER
}
