package com.recordiq.tenant;

import jakarta.persistence.EntityManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.hibernate.Session;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Runs immediately after {@link TenantContext} has been populated (i.e. after
 * {@code JwtAuthenticationFilter}) and enables the Hibernate {@code tenantFilter}
 * (see {@link com.recordiq.domain.entity.TenantAwareEntity}) for the current
 * persistence context, binding it to the current organization id.
 * <p>
 * This is the enforcement point: even if a service method forgets to add a
 * {@code WHERE organization_id = ...} clause, Hibernate silently appends it to
 * every query run against a {@code TenantAwareEntity} subtype for this request.
 */
@Component
@Order(20) // after JwtAuthenticationFilter (Order 10 by default filter registration)
public class TenantHibernateFilterAspect extends OncePerRequestFilter {

    private final EntityManager entityManager;

    public TenantHibernateFilterAspect(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                     @NonNull HttpServletResponse response,
                                     @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (TenantContext.isSet()) {
            Session session = entityManager.unwrap(Session.class);
            session.enableFilter("tenantFilter").setParameter("organizationId", TenantContext.getOrganizationId());
        }
        filterChain.doFilter(request, response);
    }
}
