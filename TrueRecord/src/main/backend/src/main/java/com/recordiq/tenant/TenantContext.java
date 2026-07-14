package com.recordiq.tenant;

import java.util.UUID;

/**
 * Holds the current request's organization (tenant) id in a ThreadLocal.
 * <p>
 * Populated by {@link TenantFilter} from the authenticated JWT and consumed by
 * the Hibernate tenant filter enabled in {@link com.recordiq.config.TenantHibernateFilterAspect}.
 * This is the backbone of "no cross-tenant data is ever addressable from the API layer".
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT_ORG = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setOrganizationId(UUID organizationId) {
        CURRENT_ORG.set(organizationId);
    }

    public static UUID getOrganizationId() {
        return CURRENT_ORG.get();
    }

    public static boolean isSet() {
        return CURRENT_ORG.get() != null;
    }

    public static void clear() {
        CURRENT_ORG.remove();
    }
}
