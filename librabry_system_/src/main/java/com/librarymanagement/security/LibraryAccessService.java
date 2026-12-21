package com.librarymanagement.security;

import com.librarymanagement.common.diagnostics.DashboardRequestTrace;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service("libraryAccess")
public class LibraryAccessService {

    public boolean canAccess(UUID targetLibraryId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (DashboardRequestTrace.current() != null) {
            if (authentication instanceof JwtAuthenticationToken) {
                DashboardRequestTrace.current().setRoles(authentication.getAuthorities().stream()
                        .map(authority -> authority.getAuthority())
                        .toList());
                DashboardRequestTrace.current().record(
                        "Authentication / JWT validation",
                        "Validate bearer JWT signature, issuer, expiration and claims",
                        true,
                        null
                );
            } else {
                DashboardRequestTrace.current().record(
                        "Authentication / JWT validation",
                        "Require an authenticated bearer JWT",
                        false,
                        new IllegalStateException("An authenticated JWT principal is required.")
                );
            }
        }

        return DashboardRequestTrace.run(
                "Library authorization",
                "Check access to library " + targetLibraryId,
                () -> {
                    boolean authorized = false;
                    if (authentication instanceof JwtAuthenticationToken jwtAuthenticationToken) {
                        boolean superAdmin = authentication.getAuthorities().stream()
                                .anyMatch(authority -> authority.getAuthority().equals("ROLE_SUPER_ADMIN"));
                        String userLibraryId = jwtAuthenticationToken.getToken().getClaimAsString("library_id");
                        authorized = superAdmin
                                || (targetLibraryId != null && targetLibraryId.toString().equals(userLibraryId));
                    }
                    if (!authorized && DashboardRequestTrace.current() != null) {
                        DashboardRequestTrace.record(
                                "Library authorization",
                                "Reject access to requested library",
                                false,
                                new IllegalStateException("The authenticated user lacks access to the requested library.")
                        );
                    }
                    return authorized;
                }
        );
    }

    public UUID currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthenticationToken)) {
            throw new IllegalStateException("An authenticated JWT principal is required.");
        }
        return UUID.fromString(jwtAuthenticationToken.getToken().getSubject());
    }

    public UUID currentLibraryId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthenticationToken)) {
            throw new IllegalStateException("An authenticated JWT principal is required.");
        }
        String libraryId = jwtAuthenticationToken.getToken().getClaimAsString("library_id");
        return libraryId == null ? null : UUID.fromString(libraryId);
    }

    public boolean isSuperAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    public boolean hasAnyRole(String... roles) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream().anyMatch(authority ->
                java.util.Arrays.stream(roles)
                        .anyMatch(role -> authority.getAuthority().equals("ROLE_" + role)));
    }
}
