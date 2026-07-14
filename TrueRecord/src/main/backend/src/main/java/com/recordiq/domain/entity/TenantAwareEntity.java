package com.recordiq.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

import java.util.UUID;

/**
 * Base class for every entity that belongs to a single organization (tenant).
 * <p>
 * Every subclass automatically gets a {@code organization_id} column and an
 * active Hibernate {@code @Filter} scoped to it. The filter is enabled per
 * Hibernate session by {@code TenantHibernateFilterAspect} using the value
 * from {@link com.recordiq.tenant.TenantContext}, so every query issued
 * through JPA/Hibernate is transparently restricted to the current tenant -
 * this is what makes cross-tenant leakage a structural impossibility rather
 * than something each repository method has to remember to do.
 */
@Getter
@Setter
@MappedSuperclass
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "organizationId", type = UUID.class))
@Filter(name = "tenantFilter", condition = "organization_id = :organizationId")
public abstract class TenantAwareEntity extends BaseEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;
}
