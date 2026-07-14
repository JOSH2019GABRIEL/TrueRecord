package com.recordiq.security;

import com.recordiq.domain.enums.RoleName;
import com.recordiq.tenant.TenantContext;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Reads the Bearer token, verifies it, and (a) populates the Spring Security
 * context with a {@link UserPrincipal}, and (b) sets {@link TenantContext} for
 * the duration of the request. Both are cleared in a finally block regardless
 * of outcome so nothing leaks onto the next request served by a pooled thread.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                     @NonNull HttpServletResponse response,
                                     @NonNull FilterChain filterChain) throws ServletException, IOException {
        try {
            String header = request.getHeader(HEADER);
            if (header != null && header.startsWith(PREFIX)) {
                String token = header.substring(PREFIX.length());
                try {
                    Claims claims = jwtService.parseAndValidate(token);
                    if (!jwtService.isRefreshToken(claims)) {
                        var userId = jwtService.extractUserId(claims);
                        var orgId = jwtService.extractOrganizationId(claims);
                        List<RoleName> roles = jwtService.extractRoles(claims).stream()
                                .map(RoleName::valueOf)
                                .toList();

                        UserPrincipal principal = new UserPrincipal(userId, orgId, claims.getSubject(), roles);
                        var authToken = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);

                        // PLATFORM_ADMIN operates across tenants and is never scoped to one org id.
                        if (!roles.contains(RoleName.PLATFORM_ADMIN)) {
                            TenantContext.setOrganizationId(orgId);
                        }
                    }
                } catch (JwtException | IllegalArgumentException ex) {
                    // Invalid/expired token: leave unauthenticated, let Spring Security's
                    // entry point return 401 for endpoints that require auth.
                    SecurityContextHolder.clearContext();
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
