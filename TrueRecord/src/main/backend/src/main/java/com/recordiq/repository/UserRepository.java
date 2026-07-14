package com.recordiq.repository;

import com.recordiq.domain.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * Login lookup must NOT be tenant-filtered by the current TenantContext
     * (there is no context yet - the user hasn't authenticated). It scopes by
     * organization slug explicitly instead. Hibernate's tenant @Filter is only
     * enabled inside authenticated request scope (see TenantHibernateFilterAspect),
     * so this query runs unfiltered by design.
     */
    @Query("select u from User u where u.email = :email and u.organizationId = :organizationId")
    Optional<User> findByEmailAndOrganizationId(@Param("email") String email, @Param("organizationId") UUID organizationId);

    List<User> findAllByOrganizationId(UUID organizationId);

    boolean existsByEmailAndOrganizationId(String email, UUID organizationId);

    long countByOrganizationIdAndActiveTrue(UUID organizationId);
}
