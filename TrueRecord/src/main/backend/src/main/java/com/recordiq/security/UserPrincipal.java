package com.recordiq.security;

import com.recordiq.domain.enums.RoleName;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Spring Security principal carrying just what request-time authorization
 * needs: user id, organization id, roles. Roles are exposed as
 * "ROLE_&lt;name&gt;" authorities so {@code hasRole("ADMIN")} in
 * {@code @PreAuthorize} works the standard Spring Security way.
 */
public class UserPrincipal implements UserDetails {

    private final UUID userId;
    private final UUID organizationId;
    private final String email;
    private final List<RoleName> roles;

    public UserPrincipal(UUID userId, UUID organizationId, String email, List<RoleName> roles) {
        this.userId = userId;
        this.organizationId = organizationId;
        this.email = email;
        this.roles = roles;
    }

    public UUID getUserId() { return userId; }
    public UUID getOrganizationId() { return organizationId; }
    public List<RoleName> getRoleNames() { return roles; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream()
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r.name()))
                .toList();
    }

    @Override
    public String getPassword() { return null; } // never loaded post-authentication

    @Override
    public String getUsername() { return email; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return true; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return true; }
}
